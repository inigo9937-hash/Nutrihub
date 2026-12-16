const { test, describe, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "gen-lang-client-0814806503";
const DATABASE_ID = "ai-studio-android-nutricat-2cec3750-1624-4d68-b621-1abc6f54aecf";

let testEnv;

function getDb(authContext) {
  return authContext.firestore({ databaseId: DATABASE_ID });
}

function validTimestamp() {
  return new Date(Date.now() - 5000);
}

function validItemPayload(userId, ts, overrides = {}) {
  return {
    userId,
    name: "Leche semidesnatada",
    category: "Lácteos",
    quantity: 2,
    unitLabel: "ud",
    unitPriceEur: 1.15,
    purchased: false,
    barcode: "8410100021011",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPricePayload(userId, ts, overrides = {}) {
  return {
    userId,
    normalizedKey: "leche_semidesnatada",
    displayName: "Leche semidesnatada",
    category: "Lácteos y Huevos",
    lastPriceEur: 1.19,
    storeName: "Supermercado Central",
    barcode: "",
    updatedAt: ts,
    ...overrides,
  };
}

function validDailyMealPayload(userId, ts, overrides = {}) {
  return {
    userId,
    dateKey: "2026-12-15",
    mealType: "Comida",
    title: "Macarrones con tomate",
    source: "photo",
    caloriesKcal: 530,
    proteinGrams: 18.0,
    carbsGrams: 72.0,
    fatGrams: 16.0,
    highSugar: false,
    highSalt: false,
    ultraprocessed: false,
    createdAt: ts,
    ...overrides,
  };
}

describe("NutriCata Firestore Security Rules", () => {
  before(async () => {
    const rules = fs.readFileSync("firestore.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules,
        host: "127.0.0.1",
        port: 8085,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  test("unauthenticated users cannot read or write shopping items, config, price history, or daily meals", async () => {
    const unauth = testEnv.unauthenticatedContext();
    const db = getDb(unauth);
    const ts = validTimestamp();

    await assertFails(db.collection("users/alice/shopping_items").get());
    await assertFails(db.doc("users/alice/shopping_items/item1").set(validItemPayload("alice", ts)));
    await assertFails(db.doc("users/alice/shopping_config/trip").get());
    await assertFails(db.collection("users/alice/price_history").get());
    await assertFails(db.collection("users/alice/daily_meals").get());
  });

  test("owner can create, list, update, and delete own shopping items", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const db = getDb(aliceCtx);
    const ts = validTimestamp();
    const itemRef = db.doc("users/alice/shopping_items/item1");

    await assertSucceeds(itemRef.set(validItemPayload("alice", ts)));
    const listSnap = await assertSucceeds(
      db.collection("users/alice/shopping_items").orderBy("createdAt", "desc").get()
    );
    assert.equal(listSnap.size, 1);

    await assertSucceeds(
      itemRef.update({
        purchased: true,
        unitPriceEur: 1.25,
        quantity: 3,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    await assertSucceeds(itemRef.delete());
  });

  test("rejects @DocumentId 'id' leakage and invalid numeric values in shopping items", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const db = getDb(aliceCtx);
    const ts = validTimestamp();

    await assertFails(
      db.doc("users/alice/shopping_items/item_leak").set(
        validItemPayload("alice", ts, { id: "item_leak" })
      )
    );
    await assertFails(
      db.doc("users/alice/shopping_items/bad_price").set(
        validItemPayload("alice", ts, { unitPriceEur: -1.0 })
      )
    );
    await assertFails(
      db.doc("users/alice/shopping_items/bad_qty").set(
        validItemPayload("alice", ts, { quantity: 0 })
      )
    );
  });

  test("prevents cross-user access and enforces immutable createdAt/userId", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const bobCtx = testEnv.authenticatedContext("bob");
    const aliceDb = getDb(aliceCtx);
    const bobDb = getDb(bobCtx);
    const ts = validTimestamp();
    const itemRef = aliceDb.doc("users/alice/shopping_items/item1");

    await assertSucceeds(itemRef.set(validItemPayload("alice", ts)));
    await assertFails(bobDb.doc("users/alice/shopping_items/item1").get());
    await assertFails(bobDb.collection("users/alice/shopping_items").get());
    await assertFails(bobDb.doc("users/alice/shopping_items/item1").delete());
    await assertFails(
      itemRef.update({
        createdAt: new Date("2020-01-01T00:00:00Z"),
        updatedAt: new Date(Date.now() - 1000),
      })
    );
  });

  test("owner can save and update shopping_config budget, cross-user denied", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const bobCtx = testEnv.authenticatedContext("bob");
    const aliceDb = getDb(aliceCtx);
    const bobDb = getDb(bobCtx);
    const ts = validTimestamp();

    const cfgRef = aliceDb.doc("users/alice/shopping_config/trip");
    await assertSucceeds(
      cfgRef.set({
        userId: "alice",
        budgetEur: 65.0,
        updatedAt: ts,
      })
    );
    await assertSucceeds(
      cfgRef.update({
        budgetEur: 80.5,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    await assertFails(bobDb.doc("users/alice/shopping_config/trip").get());
  });

  test("owner can create, update, list, and delete price_history; cross-user and invalid price denied", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const bobCtx = testEnv.authenticatedContext("bob");
    const aliceDb = getDb(aliceCtx);
    const bobDb = getDb(bobCtx);
    const ts = validTimestamp();

    const priceRef = aliceDb.doc("users/alice/price_history/leche_semidesnatada");
    await assertSucceeds(priceRef.set(validPricePayload("alice", ts)));
    await assertSucceeds(
      priceRef.update({
        lastPriceEur: 1.29,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
    const snap = await assertSucceeds(aliceDb.collection("users/alice/price_history").get());
    assert.equal(snap.size, 1);

    await assertFails(bobDb.collection("users/alice/price_history").get());
    await assertFails(
      aliceDb
        .doc("users/alice/price_history/bad")
        .set(validPricePayload("alice", ts, { lastPriceEur: -2.0 }))
    );
    await assertSucceeds(priceRef.delete());
  });

  test("owner can create, query by dateKey, and delete daily_meals; cross-user and invalid dateKey denied", async () => {
    const aliceCtx = testEnv.authenticatedContext("alice");
    const bobCtx = testEnv.authenticatedContext("bob");
    const aliceDb = getDb(aliceCtx);
    const bobDb = getDb(bobCtx);
    const ts = validTimestamp();

    const mealRef = aliceDb.doc("users/alice/daily_meals/m1");
    await assertSucceeds(mealRef.set(validDailyMealPayload("alice", ts)));

    const listSnap = await assertSucceeds(
      aliceDb
        .collection("users/alice/daily_meals")
        .where("dateKey", "==", "2026-12-15")
        .get()
    );
    assert.equal(listSnap.size, 1);

    await assertFails(bobDb.collection("users/alice/daily_meals").get());
    await assertFails(
      aliceDb
        .doc("users/alice/daily_meals/m_bad_date")
        .set(validDailyMealPayload("alice", ts, { dateKey: "15-12-2026" }))
    );
    await assertFails(
      aliceDb
        .doc("users/alice/daily_meals/m_bad_src")
        .set(validDailyMealPayload("alice", ts, { source: "manual" }))
    );
    await assertSucceeds(mealRef.delete());
  });
});
