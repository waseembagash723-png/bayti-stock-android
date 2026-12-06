const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-21b80093-3887-4fc1-b11d-53b64abdf2fa";
const pastTs = () => new Date(Date.now() - 2000);
const futureTs = () => new Date(Date.now() + 60 * 60 * 1000);

let testEnv;

describe("Bayti Stock Firestore Security Rules", () => {
  before(async () => {
    const rules = fs.readFileSync("firestore.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8085,
        rules,
      },
    });
  });

  after(async () => {
    if (testEnv) await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  function dbFor(uid) {
    const ctx = uid
      ? testEnv.authenticatedContext(uid)
      : testEnv.unauthenticatedContext();
    return ctx.firestore(DATABASE_ID);
  }

  async function seedHousehold(ownerUid = "alice", hhId = "hh_alice", code = "INV12345") {
    const now = pastTs();
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      await db.doc(`households/${hhId}`).set({
        ownerId: ownerUid,
        name: "بيت عائلة",
        inviteCode: code,
        memberUids: [ownerUid],
        currency: "SAR",
        createdAt: now,
        updatedAt: now,
      });
      await db.doc(`invite_codes/${code}`).set({
        householdId: hhId,
        ownerId: ownerUid,
        householdName: "بيت عائلة",
        active: true,
        createdAt: now,
        updatedAt: now,
      });
      await db.doc(`households/${hhId}/members/${ownerUid}`).set({
        householdId: hhId,
        userId: ownerUid,
        displayName: "Alice",
        role: "OWNER",
        memberUids: [ownerUid],
        createdAt: now,
        updatedAt: now,
      });
    });
  }

  it("denies all unauthenticated access", async () => {
    await seedHousehold();
    const anon = dbFor(null);
    await assertFails(anon.doc("users/alice").get());
    await assertFails(anon.doc("households/hh_alice").get());
    await assertFails(anon.doc("invite_codes/INV12345").get());
    await assertFails(anon.collection("households").get());
  });

  it("enforces owner-only user profile with schema & timestamp validation", async () => {
    const alice = dbFor("alice");
    const bob = dbFor("bob");
    const ts = pastTs();

    // Reject ghost field
    await assertFails(
      alice.doc("users/alice").set({
        userId: "alice",
        displayName: "Alice",
        activeHouseholdId: "hh_alice",
        language: "ar",
        themeMode: "SYSTEM",
        currency: "SAR",
        defaultSafetyDays: 5,
        extraGhost: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Reject future timestamp
    await assertFails(
      alice.doc("users/alice").set({
        userId: "alice",
        displayName: "Alice",
        activeHouseholdId: "hh_alice",
        language: "ar",
        themeMode: "SYSTEM",
        currency: "SAR",
        defaultSafetyDays: 5,
        createdAt: futureTs(),
        updatedAt: futureTs(),
      })
    );

    // Valid create
    await assertSucceeds(
      alice.doc("users/alice").set({
        userId: "alice",
        displayName: "Alice",
        email: "alice@example.com",
        activeHouseholdId: "hh_alice",
        language: "ar",
        themeMode: "SYSTEM",
        currency: "SAR",
        defaultSafetyDays: 5,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Cross-user isolation & no list
    await assertFails(bob.doc("users/alice").get());
    await assertFails(alice.collection("users").get());

    // Partial update preserves immutable createdAt
    await assertSucceeds(
      alice.doc("users/alice").update({
        language: "en",
        updatedAt: pastTs(),
      })
    );

    // Reject mutating createdAt
    await assertFails(
      alice.doc("users/alice").update({
        createdAt: new Date(Date.now() - 10000),
        updatedAt: pastTs(),
      })
    );
  });

  it("validates household creation, filtered list, invite-code join, and anti-role-escalation", async () => {
    const alice = dbFor("alice");
    const bob = dbFor("bob");
    const mallory = dbFor("mallory");
    const ts = pastTs();

    await assertSucceeds(
      alice.doc("households/hh_1").set({
        ownerId: "alice",
        name: "بيتي",
        inviteCode: "JOIN9988",
        memberUids: ["alice"],
        currency: "SAR",
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertSucceeds(
      alice.doc("invite_codes/JOIN9988").set({
        householdId: "hh_1",
        ownerId: "alice",
        householdName: "بيتي",
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Unfiltered list fails; filtered array-contains list succeeds
    await assertFails(alice.collection("households").get());
    await assertSucceeds(
      alice.collection("households").where("memberUids", "array-contains", "alice").get()
    );

    // Invite codes cannot be enumerated
    await assertFails(bob.collection("invite_codes").get());
    await assertSucceeds(bob.doc("invite_codes/JOIN9988").get());

    // Bob cannot steal ownerId when joining
    await assertFails(
      bob.doc("households/hh_1").update({
        ownerId: "bob",
        memberUids: ["alice", "bob"],
        updatedAt: pastTs(),
      })
    );

    // Bob joins validly appending self
    await assertSucceeds(
      bob.doc("households/hh_1").update({
        memberUids: ["alice", "bob"],
        updatedAt: pastTs(),
      })
    );

    // Bob cannot self-assign OWNER or ADMIN role
    await assertFails(
      bob.doc("households/hh_1/members/bob").set({
        householdId: "hh_1",
        userId: "bob",
        displayName: "Bob",
        role: "ADMIN",
        memberUids: ["alice", "bob"],
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Bob registers as MEMBER
    await assertSucceeds(
      bob.doc("households/hh_1/members/bob").set({
        householdId: "hh_1",
        userId: "bob",
        displayName: "Bob",
        role: "MEMBER",
        memberUids: ["alice", "bob"],
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Bob cannot escalate own role
    await assertFails(
      bob.doc("households/hh_1/members/bob").update({
        role: "OWNER",
        updatedAt: pastTs(),
      })
    );

    // Non-member Mallory cannot read household
    await assertFails(mallory.doc("households/hh_1").get());
  });

  it("validates products, packages, batches (WASTED lock), shopping (PURCHASED lock), and immutable transactions", async () => {
    await seedHousehold("alice", "hh_alice", "CODE7777");
    const alice = dbFor("alice");
    const outsider = dbFor("outsider");
    const ts = pastTs();

    // Product create without @DocumentId "id"
    await assertSucceeds(
      alice.doc("households/hh_alice/products/prod_rice").set({
        householdId: "hh_alice",
        nameAr: "أرز بسمتي",
        nameEn: "Basmati Rice",
        categoryId: "RICE_AND_FLOUR",
        unitCode: "kg",
        currentQuantity: 50,
        defaultLocationId: "MAIN_STORAGE",
        packageCount: 1,
        defaultPackageSize: 50,
        estimatedDailyRate: 1.5,
        safetyMarginDays: 5,
        consumptionMode: "AUTO_HISTORY",
        historyPeriodDays: 30,
        avgPurchasePrice: 200,
        lastPurchasePrice: 200,
        currency: "SAR",
        lastUsedEpochMs: Date.now(),
        memberUids: ["alice"],
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Reject writing id field
    await assertFails(
      alice.doc("households/hh_alice/products/prod_bad").set({
        id: "prod_bad",
        householdId: "hh_alice",
        nameAr: "سكر",
        nameEn: "Sugar",
        categoryId: "SUGAR_AND_SWEETS",
        unitCode: "kg",
        currentQuantity: 10,
        defaultLocationId: "KITCHEN",
        packageCount: 1,
        defaultPackageSize: 10,
        estimatedDailyRate: 0,
        safetyMarginDays: 5,
        consumptionMode: "AUTO_HISTORY",
        historyPeriodDays: 30,
        avgPurchasePrice: 0,
        lastPurchasePrice: 0,
        currency: "SAR",
        lastUsedEpochMs: 0,
        memberUids: ["alice"],
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Filtered list succeeds; unfiltered fails; outsider denied
    await assertFails(alice.collection("households/hh_alice/products").get());
    await assertSucceeds(
      alice.collection("households/hh_alice/products").where("memberUids", "array-contains", "alice").get()
    );
    await assertFails(outsider.doc("households/hh_alice/products/prod_rice").get());

    // Batch terminal state WASTED lock
    await assertSucceeds(
      alice.doc("households/hh_alice/batches/b1").set({
        householdId: "hh_alice",
        productId: "prod_rice",
        initialQuantity: 50,
        remainingQuantity: 50,
        unitCode: "kg",
        locationId: "MAIN_STORAGE",
        purchaseEpochMs: Date.now(),
        purchasePrice: 200,
        status: "ACTIVE",
        memberUids: ["alice"],
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertSucceeds(
      alice.doc("households/hh_alice/batches/b1").update({
        remainingQuantity: 0,
        status: "WASTED",
        updatedAt: pastTs(),
      })
    );
    await assertFails(
      alice.doc("households/hh_alice/batches/b1").update({
        status: "ACTIVE",
        remainingQuantity: 10,
        updatedAt: pastTs(),
      })
    );

    // Shopping item terminal state PURCHASED lock
    await assertSucceeds(
      alice.doc("households/hh_alice/shopping/s1").set({
        householdId: "hh_alice",
        productId: "prod_rice",
        nameAr: "أرز",
        nameEn: "Rice",
        quantity: 25,
        unitCode: "kg",
        packageSize: 25,
        estimatedPrice: 110,
        actualPrice: 0,
        status: "PENDING",
        autoSuggested: true,
        memberUids: ["alice"],
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertSucceeds(
      alice.doc("households/hh_alice/shopping/s1").update({
        status: "PURCHASED",
        actualPrice: 105,
        purchasedEpochMs: Date.now(),
        updatedAt: pastTs(),
      })
    );
    await assertFails(
      alice.doc("households/hh_alice/shopping/s1").update({
        status: "PENDING",
        updatedAt: pastTs(),
      })
    );

    // Transaction ledger immutability (cannot tamper with quantity/price)
    await assertSucceeds(
      alice.doc("households/hh_alice/transactions/t1").set({
        householdId: "hh_alice",
        productId: "prod_rice",
        productNameAr: "أرز",
        productNameEn: "Rice",
        type: "CONSUME",
        quantity: 1.5,
        unitCode: "kg",
        price: 0,
        actorUid: "alice",
        actorName: "Alice",
        timestampEpochMs: Date.now(),
        memberUids: ["alice"],
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertFails(
      alice.doc("households/hh_alice/transactions/t1").update({
        quantity: 99,
        updatedAt: pastTs(),
      })
    );
  });
});
