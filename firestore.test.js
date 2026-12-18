const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_rk_sani";
const OWNER_EMAIL = "hussainmonowar56640@gmail.com";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerCtx(verified = true) {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: verified,
  });
}

function userCtx(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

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

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("threads").get());
  await assertFails(db.collection("threads").doc(ALICE_UID).collection("messages").get());
  await assertFails(db.collection("products").get());
});

test("User profiles enforce PII isolation and reject extra keys", async () => {
  const now = new Date(Date.now() - 2000);
  const aliceDb = userCtx(ALICE_UID, "alice@example.com").firestore();
  const bobDb = userCtx(BOB_UID, "bob@example.com").firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read own profile; Bob cannot
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Verified owner can read and list profiles; unverified spoofed owner cannot
  await assertSucceeds(ownerCtx(true).firestore().collection("users").doc(ALICE_UID).get());
  await assertSucceeds(ownerCtx(true).firestore().collection("users").get());
  await assertFails(ownerCtx(false).firestore().collection("users").doc(ALICE_UID).get());

  // Shadow field injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: now,
    })
  );
});

test("Customer thread & messages work; cross-user and role spoofing are blocked", async () => {
  const now = new Date(Date.now() - 3000);
  const aliceDb = userCtx(ALICE_UID, "alice@example.com").firestore();
  const bobDb = userCtx(BOB_UID, "bob@example.com").firestore();
  const verifiedOwnerDb = ownerCtx(true).firestore();
  const spoofOwnerDb = ownerCtx(false).firestore();

  // Alice creates her own thread
  await assertSucceeds(
    aliceDb.collection("threads").doc(ALICE_UID).set({
      customerUid: ALICE_UID,
      customerName: "Alice",
      customerEmail: "alice@example.com",
      lastMessage: "হ্যালো আর কে সানি",
      lastSenderRole: "customer",
      unreadByOwner: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query matches Kotlin customer query; unfiltered fails
  await assertSucceeds(aliceDb.collection("threads").where("customerUid", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("threads").get());

  // Alice sends customer message
  await assertSucceeds(
    aliceDb.collection("threads").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      customerUid: ALICE_UID,
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderRole: "customer",
      text: "ফটো কালার করতে চাই",
      tag: "ফটো কালার",
      createdAt: now,
    })
  );

  // Alice cannot spoof senderRole: "owner"
  await assertFails(
    aliceDb.collection("threads").doc(ALICE_UID).collection("messages").doc("msg_spoof").set({
      customerUid: ALICE_UID,
      senderUid: ALICE_UID,
      senderName: "RK Sani",
      senderRole: "owner",
      text: "Fake owner reply",
      createdAt: now,
    })
  );

  // Extra @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("threads").doc(ALICE_UID).collection("messages").doc("msg_id").set({
      id: "msg_id",
      customerUid: ALICE_UID,
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderRole: "customer",
      text: "Bad payload",
      createdAt: now,
    })
  );

  // Bob cannot read Alice's thread or messages
  await assertFails(bobDb.collection("threads").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("threads").doc(ALICE_UID).collection("messages").get());

  // Unverified owner email spoof blocked
  await assertFails(spoofOwnerDb.collection("threads").get());
  await assertFails(spoofOwnerDb.collection("threads").doc(ALICE_UID).collection("messages").get());

  // Verified owner (RK Sani) can read all threads, read messages, reply as owner, and update thread summary
  await assertSucceeds(verifiedOwnerDb.collection("threads").get());
  await assertSucceeds(verifiedOwnerDb.collection("threads").doc(ALICE_UID).collection("messages").get());
  await assertSucceeds(
    verifiedOwnerDb.collection("threads").doc(ALICE_UID).collection("messages").doc("msg_reply").set({
      customerUid: ALICE_UID,
      senderUid: OWNER_UID,
      senderName: "আর কে সানি",
      senderRole: "owner",
      text: "অবশ্যই, ছবিটি পাঠিয়ে দিন!",
      tag: "রিপ্লাই",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedOwnerDb.collection("threads").doc(ALICE_UID).update({
      lastMessage: "অবশ্যই, ছবিটি পাঠিয়ে দিন!",
      lastSenderRole: "owner",
      unreadByOwner: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Messages are immutable (update denied even for owner)
  await assertFails(
    verifiedOwnerDb.collection("threads").doc(ALICE_UID).collection("messages").doc("msg_1").update({
      text: "Edited",
    })
  );
});

test("Products catalog supports signed-in reads and owner/creator writes only", async () => {
  const now = new Date(Date.now() - 2000);
  const aliceDb = userCtx(ALICE_UID, "alice@example.com").firestore();
  const bobDb = userCtx(BOB_UID, "bob@example.com").firestore();
  const verifiedOwnerDb = ownerCtx(true).firestore();

  await assertSucceeds(
    aliceDb.collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "সিনেমা LUT প্যাক",
      category: "প্রিসেট ও লুট",
      priceTaka: 450,
      description: "কালার গ্রেডিং প্যাক",
      drawableKey: "img_product_lut",
      inStock: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Any signed-in user can read catalog
  await assertSucceeds(bobDb.collection("products").get());

  // Bob cannot edit or delete Alice's product
  await assertFails(
    bobDb.collection("products").doc("prod_1").update({
      priceTaka: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("products").doc("prod_1").delete());

  // Creator can edit own product while preserving createdAt/userId
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_1").update({
      priceTaka: 499,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified owner admin can moderate/update/delete any product
  await assertSucceeds(
    verifiedOwnerDb.collection("products").doc("prod_1").update({
      inStock: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(verifiedOwnerDb.collection("products").doc("prod_1").delete());
});
