const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const CHARLIE_UID = "charlie_uid_303";
const CHAT_ID = `${ALICE_UID}_${BOB_UID}`;

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("friend_codes").doc("BC-ALICE1").get());
  await assertFails(unauthDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      photoUrl: "",
      friendCode: "BC-ALICE1",
      statusMessage: "Hi",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Users collection: owner profile CRUD succeeds, cross-user PII and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Valid Kotlin-mirrored UserProfile create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      photoUrl: "",
      friendCode: "BC-ALICE1",
      statusMessage: "Available",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner read and partial update succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Sharma",
      statusMessage: "Busy coding",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write blocked (protects email PII)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );

  // Shadow/ghost field & immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Friend codes: exact get by signed-in user succeeds, list scraping and cross-user mutation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("friend_codes").doc("BC-ALICE1").set({
      uid: ALICE_UID,
      code: "BC-ALICE1",
      displayName: "Alice",
      photoUrl: "",
      statusMessage: "Available",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can look up exact code
  await assertSucceeds(bobDb.collection("friend_codes").doc("BC-ALICE1").get());

  // List query on friend_codes must fail (prevents user enumeration)
  await assertFails(bobDb.collection("friend_codes").get());

  // Bob cannot hijack Alice's code
  await assertFails(
    bobDb.collection("friend_codes").doc("BC-ALICE1").update({
      displayName: "Bob Hijack",
      updatedAt: pastDate(1000),
    })
  );
});

test("Chat rooms and messages: participant isolation, deterministic chatId, queries, edit, react, and soft-delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(10000);

  // Deterministic chatId enforced
  await assertFails(
    aliceDb.collection("chats").doc(`${BOB_UID}_${ALICE_UID}`).set({
      participantUids: [ALICE_UID, BOB_UID],
      user1Uid: ALICE_UID,
      user1Name: "Alice",
      user1Photo: "",
      user2Uid: BOB_UID,
      user2Name: "Bob",
      user2Photo: "",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageAt: ts,
      createdBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid chat creation
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).set({
      participantUids: [ALICE_UID, BOB_UID],
      user1Uid: ALICE_UID,
      user1Name: "Alice",
      user1Photo: "",
      user2Uid: BOB_UID,
      user2Name: "Bob",
      user2Photo: "",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageAt: ts,
      createdBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered Kotlin chat list query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("chats").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("chats").get());

  // Non-participant Charlie blocked
  await assertFails(charlieDb.collection("chats").doc(CHAT_ID).get());

  // Alice sends a valid message
  const msgRef = aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      chatId: CHAT_ID,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      text: "Namaste Bob!",
      replyToMessageId: "",
      replyToPreview: "",
      reaction: "",
      edited: false,
      deleted: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Update chat summary
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).update({
      lastMessageText: "Namaste Bob!",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: pastDate(4500),
      updatedAt: pastDate(4500),
    })
  );

  // Bob's filtered messages query succeeds and reads msg_1; Charlie cannot read Bob/Alice messages
  const bobSnap = await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  if (bobSnap.size !== 1) {
    throw new Error(`Expected 1 message for Bob, got ${bobSnap.size}`);
  }
  const charlieEmptySnap = await assertSucceeds(
    charlieDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID)
      .get()
  );
  if (charlieEmptySnap.size !== 0) {
    throw new Error(`Expected 0 messages for Charlie, got ${charlieEmptySnap.size}`);
  }
  await assertFails(
    charlieDb.collection("chats").doc(CHAT_ID).collection("messages").get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").get()
  );

  // Bob can react to Alice's message, but cannot edit Alice's text
  await assertSucceeds(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      reaction: "❤️",
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      text: "Edited by Bob",
      edited: true,
      updatedAt: pastDate(2500),
    })
  );

  // Alice can edit her message
  await assertSucceeds(
    msgRef.update({
      text: "Namaste Bob! Kaise ho?",
      edited: true,
      updatedAt: pastDate(2000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    msgRef.update({
      text: "Future msg",
      edited: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Alice soft-deletes her message; terminal lock prevents subsequent edits/reactions
  await assertSucceeds(
    msgRef.update({
      text: "Message deleted",
      deleted: true,
      reaction: "",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      reaction: "👍",
      updatedAt: pastDate(500),
    })
  );
});
