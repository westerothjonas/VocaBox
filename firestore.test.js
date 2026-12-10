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

test("Unauthenticated users cannot read or write profiles, decks, cards, or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("decks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Jonas99",
      email: "jonas@example.de",
      nativeLanguage: "Deutsch",
      targetLanguage: "Englisch",
      dailyGoal: 15,
      streakDays: 0,
      lastStudyEpochDay: 0,
      todayReviewedCount: 0,
      totalXp: 0,
      avatarBase64: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create English profile, deck, card, and session; non-Englisch and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Reject non-Englisch targetLanguage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Jonas99",
      email: "jonas@example.de",
      nativeLanguage: "Deutsch",
      targetLanguage: "Spanisch",
      dailyGoal: 15,
      streakDays: 0,
      lastStudyEpochDay: 0,
      todayReviewedCount: 0,
      totalXp: 0,
      avatarBase64: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid English profile with optional avatarBase64
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Jonas99",
      email: "jonas@example.de",
      nativeLanguage: "Deutsch",
      targetLanguage: "Englisch",
      dailyGoal: 15,
      streakDays: 0,
      lastStudyEpochDay: 0,
      todayReviewedCount: 0,
      totalXp: 0,
      avatarBase64: "abc123",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on Nickname + avatarBase64 + dailyGoal succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "JonasPro",
      dailyGoal: 25,
      avatarBase64: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid English deck
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("decks").doc("deck_1").set({
      userId: ALICE_UID,
      title: "Alltag & Reisen",
      description: "Wichtige Ausdrücke",
      sourceLanguage: "Deutsch",
      targetLanguage: "Englisch",
      accentColorIndex: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid card referencing existing deck
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cards").doc("card_1").set({
      userId: ALICE_UID,
      deckId: "deck_1",
      word: "serendipity",
      translation: "glücklicher Zufall",
      phonetic: "/ˌser.ənˈdɪp.ə.ti/",
      partOfSpeech: "Nomen",
      exampleSentence: "Finding that café was serendipity.",
      notes: "",
      easeFactor: 2.5,
      intervalDays: 0,
      repetitions: 0,
      nextReviewAt: Date.now(),
      lastReviewedAt: 0,
      timesCorrect: 0,
      timesIncorrect: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid study session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      deckTitle: "Alltag & Reisen",
      mode: "FLASHCARDS",
      cardsReviewed: 5,
      correctCount: 4,
      xpEarned: 45,
      completedAt: now,
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacker",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.de",
      nativeLanguage: "Deutsch",
      targetLanguage: "Englisch",
      dailyGoal: 15,
      streakDays: 0,
      lastStudyEpochDay: 0,
      todayReviewedCount: 0,
      totalXp: 0,
      avatarBase64: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("decks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Pwned",
      updatedAt: now,
    })
  );
});
