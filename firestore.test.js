const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_omniai";
const BOB_UID = "bob_omniai";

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

test("Unauthenticated users are denied on all OmniAI collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("skills").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("mcpConfigs").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Nope",
      providerId: "openai",
      modelId: "gpt-4o",
      pinned: false,
      messageCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can list empty collections and perform valid Conversation & Message lifecycle", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  // Empty subcollection list must succeed
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("conversations").get());

  // Create conversation mirroring Kotlin payload (no @DocumentId `id`)
  const convRef = alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_01");
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Android Architecture",
      providerId: "openai",
      modelId: "gpt-4o",
      pinned: false,
      messageCount: 1,
      lastPreview: "Hello OmniAI",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update keeping createdAt immutable
  await assertSucceeds(
    convRef.update({
      title: "Android Architecture v2",
      pinned: true,
      updatedAt: now,
    })
  );

  // Immutable createdAt mutation must fail
  await assertFails(
    convRef.update({
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_future").set({
      userId: ALICE_UID,
      title: "Future",
      providerId: "openai",
      modelId: "gpt-4o",
      pinned: false,
      messageCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Create message in subcollection
  const msgRef = convRef.collection("messages").doc("msg_01");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_01",
      role: "user",
      content: "Explain Compose state",
      createdAt: past,
    })
  );

  // Invalid role must fail
  await assertFails(
    convRef.collection("messages").doc("msg_bad_role").set({
      userId: ALICE_UID,
      conversationId: "conv_01",
      role: "hacker",
      content: "bad",
      createdAt: past,
    })
  );

  // Shadow extra field must fail
  await assertFails(
    convRef.collection("messages").doc("msg_shadow").set({
      userId: ALICE_UID,
      conversationId: "conv_01",
      role: "user",
      content: "shadow",
      apiKey: "sk-leak",
      createdAt: past,
    })
  );
});

test("Owner can manage Skills and non-secret McpConfigs; secret fields rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("skills").doc("skill_rev").set({
      userId: ALICE_UID,
      name: "Code Reviewer",
      description: "Thorough code review checklist",
      category: "Engineering",
      systemInstructions: "Review code for clarity and bugs.",
      tags: ["code", "review"],
      installed: true,
      enabled: true,
      builtIn: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid non-secret MCP config
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("mcpConfigs").doc("mcp_github").set({
      userId: ALICE_UID,
      name: "GitHub",
      presetType: "github",
      endpointUrl: "https://api.githubcopilot.com/mcp/",
      enabled: true,
      description: "Repositories and PR tools",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject authToken field inside MCP config (secrets must stay on device)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("mcpConfigs").doc("mcp_leak").set({
      userId: ALICE_UID,
      name: "GitHub Leak",
      presetType: "github",
      endpointUrl: "https://api.githubcopilot.com/mcp/",
      enabled: true,
      authToken: "ghp_secret",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's data", async () => {
  const past = new Date(Date.now() - 4000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_a").set({
      userId: ALICE_UID,
      title: "Private",
      providerId: "anthropic",
      modelId: "claude-3-5-sonnet",
      pinned: false,
      messageCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ALICE_UID).collection("skills").doc("skill_a").set({
      userId: ALICE_UID,
      name: "Private Skill",
      description: "Mine",
      category: "Custom",
      systemInstructions: "Do not share.",
      tags: [],
      installed: true,
      enabled: true,
      builtIn: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_a").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_a").delete());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("skills").doc("skill_a").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("skills").doc("skill_a").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
