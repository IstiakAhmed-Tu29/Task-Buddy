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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("milestones").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("journalEntries").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Unauth task",
      description: "",
      dueDate: "2026-12-03",
      priority: "NORMAL",
      status: "PENDING",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile & settings: owner CRUD succeeds, cross-user and ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      lastLoginAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice 2",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or overwrite Alice's profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Settings
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      themeMode: "DARK",
      notificationsEnabled: true,
      defaultReminderMinutesBefore: 15,
      autoBackupReminder: false,
      version: 1,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      themeMode: "LIGHT",
      version: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
});

test("Tasks: owner create, partial update, status toggle, and cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Design architecture",
      description: "Offline-first Room + Firestore",
      dueDate: "2026-12-03",
      priority: "HIGH",
      status: "PENDING",
      version: 1,
      clientUpdatedAtMillis: Date.now() - 10000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Complete and undo completion
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      completedAtMillis: Date.now(),
      version: 2,
      clientUpdatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "PENDING",
      version: 3,
      clientUpdatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List own tasks (even empty or populated)
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Reject @DocumentId "id" key inside body
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_bad").set({
      id: "task_bad",
      userId: ALICE_UID,
      title: "Bad id key",
      description: "",
      dueDate: "2026-12-03",
      priority: "NORMAL",
      status: "PENDING",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt update
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_future").set({
      userId: ALICE_UID,
      title: "Future",
      description: "",
      dueDate: "2026-12-03",
      priority: "LOW",
      status: "PENDING",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot list, read, update, or delete Alice's tasks
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").delete());
});

test("Projects, Milestones, and Journal Entries enforce parent existence and ownership", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Milestone without existing parent project must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("milestones").doc("m_orphan").set({
      userId: ALICE_UID,
      projectId: "missing_proj",
      title: "Orphan milestone",
      description: "",
      completed: false,
      sortOrder: 0,
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create parent project
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "Daily Task Manager",
      description: "Production Android app",
      startDate: "2026-12-01",
      targetDate: "2026-12-31",
      status: "ACTIVE",
      colorHex: "#8B72FF",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create milestone under existing project
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("milestones").doc("m_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      title: "Build Room DB",
      description: "Offline storage",
      completed: false,
      sortOrder: 0,
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle milestone completion
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("milestones").doc("m_1").update({
      completed: true,
      completedAtMillis: Date.now(),
      version: 2,
      clientUpdatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create journal entry under existing project
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("journalEntries").doc("j_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      activityDate: "2026-12-03",
      workDescription: "Implemented sync engine",
      hoursSpent: 3.5,
      notes: "Conflict resolution tested",
      blockers: "",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range hoursSpent
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("journalEntries").doc("j_bad").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      activityDate: "2026-12-03",
      workDescription: "Too many hours",
      hoursSpent: 30.0,
      notes: "",
      blockers: "",
      version: 1,
      clientUpdatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read Alice's projects, milestones, or journals
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("milestones").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("journalEntries").get());
});

test("App update config: signed-in users can read android version doc, clients cannot list or write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("appConfig").doc("android").set({
      latestVersionCode: 2,
      latestVersionName: "1.1.0",
      releaseNotes: "Performance improvements",
      downloadUrl: "https://play.google.com/store/apps/details?id=com.aistudio.dailytaskmanager.vqmzpk",
      mandatory: false,
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(unauth.collection("appConfig").doc("android").get());
  await assertSucceeds(alice.collection("appConfig").doc("android").get());
  await assertFails(alice.collection("appConfig").get());
  await assertFails(
    alice.collection("appConfig").doc("android").set({
      latestVersionCode: 99,
      latestVersionName: "9.9.9",
    })
  );
});
