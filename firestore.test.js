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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Andi Pratama",
    email: "andi@example.com",
    major: "TKJ",
    grade: 10,
    points: 120,
    streakDays: 3,
    lastPracticeDate: "2026-12-02",
    badges: ["ahli_subnetting"],
    dailyPdfUploads: 1,
    dailyUploadDate: "2026-12-02",
    pdfQuestionsCreatedCount: 5,
    onboardingCompleted: true,
    createdAt: now,
    updatedAt: now,
    ...extra,
  };
}

function validPdfUpload(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    filename: "Modul_Subnetting_TKJ.pdf",
    pageCount: 12,
    major: "TKJ",
    topic: "Subnetting CIDR/VLSM",
    status: "processing",
    questionsGenerated: 0,
    createdAt: now,
    updatedAt: now,
    ...extra,
  };
}

function validQuestion(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    pdfUploadId: "upload_1",
    questionText: "Berapa jumlah host usable pada subnet /26?",
    options: ["30", "62", "64", "126"],
    correctAnswer: "B",
    explanations: [
      "Metode 1: 32 - 26 = 6 bit host -> 2^6 - 2 = 62 host.",
      "Metode 2: Subnet mask /26 adalah 255.255.255.192, blok 64 alamat, kurangi network & broadcast = 62.",
    ],
    hints: [
      "Hitung jumlah bit 0 pada bagian host.",
      "Gunakan rumus 2^n - 2 untuk host usable.",
      "Untuk /26, n = 32 - 26 = 6.",
    ],
    sourcePdfName: "Modul_Subnetting_TKJ.pdf",
    sourcePage: 3,
    topic: "Subnetting CIDR/VLSM",
    cpElement: "Aljabar & Fungsi",
    major: "TKJ",
    grade: 10,
    difficulty: "Sedang",
    questionType: "Numerasi Murni",
    favorite: false,
    sourceType: "PDF",
    createdAt: now,
    updatedAt: now,
    ...extra,
  };
}

function validAttempt(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    mode: "FOKUS",
    major: "TKJ",
    topic: "Subnetting CIDR/VLSM",
    cpElement: "Aljabar & Fungsi",
    sourceType: "PDF",
    totalQuestions: 5,
    correctCount: 4,
    durationSeconds: 185,
    earnedPoints: 80,
    createdAt: now,
    ...extra,
  };
}

function validLeaderboardEntry(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Andi Pratama",
    major: "TKJ",
    points: 200,
    streakDays: 3,
    badgeCount: 1,
    questionsSolved: 15,
    updatedAt: now,
    ...extra,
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("leaderboard").orderBy("points", "desc").limit(25).get()
  );
});

test("UserProfile: owner create/read/partial update succeeds, cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user PII read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      points: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner partial update allowed fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      major: "RPL",
      grade: 11,
      points: 200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable email / createdAt & ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "hijack@example.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("PdfUploads: lifecycle transitions & terminal completed lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("pdf_uploads")
    .doc("upload_1");

  await assertSucceeds(ref.set(validPdfUpload(ALICE_UID)));
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pdf_uploads")
      .get()
  );

  // Transition processing -> completed
  await assertSucceeds(
    ref.update({
      status: "completed",
      questionsGenerated: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents mutation after completed
  await assertFails(
    ref.update({
      status: "processing",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pdf_uploads")
      .get()
  );
});

test("Questions & Attempts: owner CRUD, review edits, immutable attempts, @DocumentId guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const qRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("questions")
    .doc("q_1");

  await assertSucceeds(qRef.set(validQuestion(ALICE_UID)));
  await assertSucceeds(
    qRef.update({
      favorite: true,
      difficulty: "Sulit",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questions")
      .doc("q_2")
      .set(validQuestion(ALICE_UID, { id: "q_2" }))
  );

  const aRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("attempts")
    .doc("att_1");
  await assertSucceeds(aRef.set(validAttempt(ALICE_UID)));
  await assertFails(aRef.update({ correctCount: 5 }));
});

test("Leaderboard: bounded query succeeds (empty and populated), unbounded list & cross-user write fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Bounded query on empty leaderboard
  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .where("points", ">=", 0)
      .orderBy("points", "desc")
      .limit(25)
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardEntry(ALICE_UID))
  );

  // Bounded query on populated leaderboard
  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .where("points", ">=", 0)
      .orderBy("points", "desc")
      .limit(25)
      .get()
  );

  // Unbounded list rejected
  await assertFails(bobDb.collection("leaderboard").get());

  // Cross-user write rejected
  await assertFails(
    bobDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardEntry(ALICE_UID))
  );
});
