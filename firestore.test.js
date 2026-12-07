const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_teacher_1";
const BOB_UID = "bob_teacher_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStudentPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    slNo: 1,
    regNo: "MKU/26/648",
    name: "SK MASUD",
    className: "Class I (Nazira 1 A)",
    sunday: "A",
    monday: "P",
    tuesday: "",
    wednesday: "",
    thursday: "",
    friday: "",
    saturday: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write student records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/students`).doc("stu_1").set(validStudentPayload(ALICE_UID))
  );
});

test("Authenticated owner can list empty collection, create, partial update, and delete student", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection(`users/${ALICE_UID}/students`);

  // Empty list query matching Kotlin repository .snapshots()
  await assertSucceeds(col.orderBy("slNo", "asc").get());

  // Create without @DocumentId 'id' field
  await assertSucceeds(col.doc("stu_1").set(validStudentPayload(ALICE_UID)));

  // Partial day toggle update
  await assertSucceeds(
    col.doc("stu_1").update({
      tuesday: "P",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List populated collection
  await assertSucceeds(col.orderBy("slNo", "asc").get());

  // Delete student
  await assertSucceeds(col.doc("stu_1").delete());
});

test("Rejects shadow fields, @DocumentId id key, invalid status, future timestamp, and createdAt mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection(`users/${ALICE_UID}/students`);

  await assertFails(
    col.doc("stu_bad_id").set({
      id: "stu_bad_id",
      ...validStudentPayload(ALICE_UID),
    })
  );

  await assertFails(
    col.doc("stu_shadow").set({
      isAdmin: true,
      ...validStudentPayload(ALICE_UID),
    })
  );

  await assertFails(
    col.doc("stu_bad_status").set(validStudentPayload(ALICE_UID, { monday: "X" }))
  );

  await assertFails(
    col.doc("stu_future").set(
      validStudentPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(col.doc("stu_1").set(validStudentPayload(ALICE_UID)));

  // Reject mutating createdAt or userId
  await assertFails(
    col.doc("stu_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    col.doc("stu_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's students", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection(`users/${ALICE_UID}/students`)
      .doc("stu_1")
      .set(validStudentPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).doc("stu_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/students`).doc("stu_1").update({
      monday: "A",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).doc("stu_1").delete());
});
