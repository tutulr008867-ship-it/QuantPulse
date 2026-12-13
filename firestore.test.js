const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_quant_1";
const BOB_UID = "bob_trader_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write positions, alerts, or preferences", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("positions").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("positions")
      .doc("pos_1")
      .set({
        userId: ALICE_UID,
        symbol: "XAU/USD",
        assetClass: "METAL",
        side: "LONG",
        status: "OPEN",
        quantity: 1.5,
        entryPrice: 2650.0,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("alerts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get());
});

test("Cross-user isolation blocks Bob from Alice's subcollections", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("positions")
      .doc("pos_alice")
      .set({
        userId: ALICE_UID,
        symbol: "EUR/USD",
        assetClass: "FOREX",
        side: "LONG",
        status: "OPEN",
        quantity: 10000,
        entryPrice: 1.085,
        createdAt: created,
        updatedAt: created,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("positions").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("positions").doc("pos_alice").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("positions")
      .doc("pos_alice")
      .update({ quantity: 999, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner position lifecycle: create OPEN, edit, close CLOSED, reject post-close edit and ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const posRef = aliceDb.collection("users").doc(ALICE_UID).collection("positions").doc("pos_1");

  // Valid create (no @DocumentId id field)
  await assertSucceeds(
    posRef.set({
      userId: ALICE_UID,
      symbol: "BTC/USDT",
      assetClass: "CRYPTO",
      side: "LONG",
      status: "OPEN",
      quantity: 0.25,
      entryPrice: 92400.0,
      stopLoss: 90100.0,
      takeProfit: 98500.0,
      notes: "Liquidity sweep + Bullish FVG",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Edit open position
  await assertSucceeds(
    posRef.update({
      takeProfit: 99200.0,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Close position
  await assertSucceeds(
    posRef.update({
      status: "CLOSED",
      exitPrice: 97800.0,
      realizedPnl: 1350.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot update after CLOSED
  await assertFails(
    posRef.update({
      takeProfit: 100000.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("positions").doc("pos_2").set({
      id: "pos_2",
      userId: ALICE_UID,
      symbol: "WTI",
      assetClass: "ENERGY",
      side: "SHORT",
      status: "OPEN",
      quantity: 10,
      entryPrice: 70.5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("positions").doc("pos_3").set({
      userId: ALICE_UID,
      symbol: "WTI",
      assetClass: "ENERGY",
      side: "SHORT",
      status: "OPEN",
      quantity: 10,
      entryPrice: 70.5,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner alerts and dashboard preferences create, update, and list succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const alertRef = aliceDb.collection("users").doc(ALICE_UID).collection("alerts").doc("alert_1");
  await assertSucceeds(
    alertRef.set({
      userId: ALICE_UID,
      symbol: "XAU/USD",
      assetClass: "METAL",
      alertType: "SMC_SWEEP",
      timeframe: "1H",
      targetPrice: 0.0,
      enabled: true,
      triggered: false,
      triggerCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alertRef.update({
      triggered: true,
      triggerCount: 1,
      lastMessage: "Sell-Side Liquidity swept at 2642.50",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("alerts").get());

  const prefRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("preferences")
    .doc("dashboard");
  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      themeMode: "DARK",
      widgetOrder: ["PORTFOLIO", "PREMIUM_DISCOUNT", "SIGNALS", "MARKETS"],
      hiddenWidgets: [],
      pinnedSymbols: ["EUR/USD", "XAU/USD", "WTI", "BTC/USDT"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    prefRef.update({
      themeMode: "LIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
