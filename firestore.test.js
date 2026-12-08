const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nexora_123";
const BOB_UID = "bob_nexora_456";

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredTheme: "DARK",
      preferredLanguage: "EN",
      defaultModelId: "gemini-4-hydrogen",
      notificationsEnabled: true,
      totalRequests: 0,
      totalEstimatedTokens: 0,
      totalErrors: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and partially update UserProfile; ghost fields and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredTheme: "DARK",
      preferredLanguage: "EN",
      defaultModelId: "gemini-4-hydrogen",
      notificationsEnabled: true,
      totalRequests: 0,
      totalEstimatedTokens: 0,
      totalErrors: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "BN",
      totalRequests: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Owner can manage conversations, messages, projects, files, notifications, usage, images, and reports with strict isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Conversation + Message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      title: "Build Android App",
      modelId: "gemini-4-hydrogen",
      providerName: "Firebase AI Logic",
      language: "EN",
      lastMessagePreview: "Let's design it",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      role: "user",
      content: "Create a Kotlin Compose app",
      estimatedTokens: 12,
      createdAt: now,
    })
  );

  // Project + File
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      name: "Nexora Demo",
      description: "Android project",
      projectType: "ANDROID_APP",
      framework: "Kotlin Compose",
      status: "ACTIVE",
      fileCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").collection("files").doc("file_1").set({
      path: "MainActivity.kt",
      language: "kotlin",
      content: "class MainActivity",
      sizeBytes: 18,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Notification create + mark read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      title: "Project Ready",
      body: "Scaffold created",
      category: "BUILD",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
    })
  );

  // UsageRecord, GeneratedImage, ResearchReport
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("usageRecords").doc("usage_1").set({
      module: "AI_CHAT",
      provider: "Firebase AI Logic",
      modelId: "gemini-4-hydrogen",
      estimatedInputTokens: 20,
      estimatedOutputTokens: 100,
      success: true,
      latencyMs: 850,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("generatedImages").doc("img_1").set({
      prompt: "Cyberpunk city",
      style: "Digital Art",
      aspectRatio: "1:1",
      modelId: "gemini-nano-banana-2.1",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("researchReports").doc("rep_1").set({
      title: "Kotlin Multiplatform",
      query: "Compare KMP vs Flutter",
      summary: "Detailed report",
      sourceType: "RESEARCH",
      sources: ["https://kotlinlang.org"],
      createdAt: now,
    })
  );

  // Bob cannot list or write Alice's collections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").delete());

  // Reject future timestamp & extra @DocumentId 'id' key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad").set({
      id: "proj_bad",
      name: "Bad",
      description: "",
      projectType: "ANDROID_APP",
      framework: "Kotlin",
      status: "ACTIVE",
      fileCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("usageRecords").doc("usage_future").set({
      module: "AI_CHAT",
      provider: "Firebase AI Logic",
      modelId: "gemini-4-hydrogen",
      estimatedInputTokens: 1,
      estimatedOutputTokens: 1,
      success: true,
      latencyMs: 10,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
