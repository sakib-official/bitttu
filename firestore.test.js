const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "marufna01@gmail.com";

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

test("Unauthenticated user cannot read or write any exchange collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("kyc_requests").get());
  await assertFails(
    unauthDb.collection("deposit_requests").doc("dep_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      asset: "USDT",
      network: "TRC20",
      depositAddress: "TXyz1234567890abc",
      amount: 500,
      txId: "0xabc123456",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile, wallet, address book, orders, and positions enforce owner isolation and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Create Alice's profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice Trader",
      kycStatus: "UNVERIFIED",
      favoriteSymbols: ["BTCUSDT", "ETHUSDT"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field or self-initializing VERIFIED status
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      kycStatus: "VERIFIED",
      favoriteSymbols: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's profile or write Alice's wallet
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wallets").doc("USDT").set({
      asset: "USDT",
      spotAvailable: 999999,
      spotFrozen: 0,
      futuresAvailable: 0,
      futuresFrozen: 0,
      updatedAt: now,
    })
  );

  // Alice creates her USDT wallet and external address
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("USDT").set({
      asset: "USDT",
      spotAvailable: 1000,
      spotFrozen: 0,
      futuresAvailable: 0,
      futuresFrozen: 0,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("address_book").doc("addr_1").set({
      label: "Ledger Cold",
      asset: "USDT",
      network: "TRC20",
      address: "T9yD14Nj9j7xAB4dbGeiX9h8unkKHxuWwb",
      whitelisted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice places Spot order & Futures position
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").set({
      marketType: "SPOT",
      symbol: "BTCUSDT",
      side: "BUY",
      orderType: "LIMIT",
      price: 95000,
      quantity: 0.01,
      filledQty: 0,
      leverage: 1,
      marginMode: "CROSS",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("positions").doc("pos_1").set({
      symbol: "BTCUSDT",
      side: "LONG",
      marginMode: "ISOLATED",
      leverage: 20,
      entryPrice: 95000,
      size: 0.1,
      margin: 475,
      tpPrice: 102000,
      slPrice: 92000,
      status: "OPEN",
      realizedPnl: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Manual KYC, Deposit, and Withdrawal queues enforce filtered queries and Admin Review rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("deposit_requests").doc("dep_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      asset: "USDT",
      network: "TRC20",
      depositAddress: "TXyz1234567890abc",
      amount: 1000,
      txId: "txid_987654321",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped user query succeeds; unfiltered query fails for non-admin
  await assertSucceeds(aliceDb.collection("deposit_requests").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("deposit_requests").get());
  await assertFails(bobDb.collection("deposit_requests").where("userId", "==", ALICE_UID).get());

  // Spoofed unverified admin email cannot list all requests
  await assertFails(spoofAdminDb.collection("deposit_requests").get());

  // Verified platform admin can list and approve, and once APPROVED, terminal lock prevents non-admin edits
  await assertSucceeds(adminDb.collection("deposit_requests").get());
  await assertSucceeds(
    adminDb.collection("deposit_requests").doc("dep_1").update({
      status: "APPROVED",
      reviewNote: "Verified on Tronscan",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("deposit_requests").doc("dep_1").update({
      status: "REJECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("kyc_requests").doc("kyc_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      fullName: "Alice Trader",
      country: "Singapore",
      documentType: "PASSPORT",
      documentNumber: "S1234567A",
      frontDocLabel: "passport_front.jpg",
      selfieLabel: "selfie.jpg",
      status: "PENDING",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
