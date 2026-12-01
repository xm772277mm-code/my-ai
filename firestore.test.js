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

function validNodePayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "مفهوم الطاقة المتجددة",
    content: "الطاقة الشمسية تتحول إلى كهرباء عبر الخلايا الكهروضوئية.",
    domain: "العلوم",
    nodeType: "ROOT",
    parentNodeId: "",
    branchRelation: "",
    sourceId: "src_1",
    sourceName: "lesson.txt",
    keywords: ["طاقة", "شمسية"],
    depth: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSourcePayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "درس الطاقة",
    sourceType: "FILE",
    fileName: "lesson.txt",
    rawContent: "الطاقة الشمسية مصدر نظيف...",
    extractedCount: 2,
    branchedCount: 3,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validChatPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    sender: "AI",
    text: "بناءً على ما تعلمته، يمكن استثمار الطاقة الشمسية في تحلية المياه.",
    reasoningMode: "HIGH_THINKING",
    usedNodeTitles: ["مفهوم الطاقة المتجددة"],
    branchedInsights: ["ربط الطاقة الشمسية بتحلية المياه"],
    groundingSources: [],
    thoughtSummary: "تفريع منطقي من عقدة الطاقة.",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBrainConfigPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    modelName: "نواة الصفري v1",
    strictZeroMode: true,
    systemPersona: "أجب بدقة وفق المفاهيم المتعلمة.",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("knowledge_nodes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("knowledge_nodes").doc("node_1").set(validNodePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("teaching_sources").doc("src_1").set(validSourcePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1").set(validChatPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("brain_settings").doc("default").set(validBrainConfigPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid KnowledgeNode create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const nodesCol = aliceDb.collection("users").doc(ALICE_UID).collection("knowledge_nodes");

  await assertSucceeds(nodesCol.doc("node_1").set(validNodePayload(ALICE_UID)));
  await assertSucceeds(nodesCol.get());

  await assertSucceeds(
    nodesCol.doc("node_1").update({
      title: "الطاقة الشمسية المتقدمة",
      content: "تم تحديث الشرح بمعلومات إضافية.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    nodesCol.doc("node_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject unexpected @DocumentId 'id' field on create
  await assertFails(
    nodesCol.doc("node_2").set({
      id: "node_2",
      ...validNodePayload(ALICE_UID),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    nodesCol.doc("node_3").set({
      ...validNodePayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(nodesCol.doc("node_1").delete());
});

test("Authenticated owner: TeachingSource, ChatMessage, and BrainConfig CRUD & constraints", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userDoc.collection("teaching_sources").doc("src_1").set(validSourcePayload(ALICE_UID)));
  await assertSucceeds(
    userDoc.collection("teaching_sources").doc("src_1").update({
      branchedCount: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(userDoc.collection("chat_messages").doc("msg_1").set(validChatPayload(ALICE_UID)));
  // Chat messages are immutable
  await assertFails(
    userDoc.collection("chat_messages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(userDoc.collection("brain_settings").doc("default").set(validBrainConfigPayload(ALICE_UID)));
  await assertSucceeds(
    userDoc.collection("brain_settings").doc("default").update({
      strictZeroMode: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's knowledge, sources, or chat", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobRef = ctx.firestore().collection("users").doc(BOB_UID);
    await bobRef.collection("knowledge_nodes").doc("bob_node").set(validNodePayload(BOB_UID));
    await bobRef.collection("teaching_sources").doc("bob_src").set(validSourcePayload(BOB_UID));
    await bobRef.collection("chat_messages").doc("bob_msg").set(validChatPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobUserRef = aliceDb.collection("users").doc(BOB_UID);

  await assertFails(bobUserRef.collection("knowledge_nodes").get());
  await assertFails(bobUserRef.collection("knowledge_nodes").doc("bob_node").get());
  await assertFails(bobUserRef.collection("knowledge_nodes").doc("bob_node").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobUserRef.collection("teaching_sources").doc("bob_src").delete());
  await assertFails(bobUserRef.collection("chat_messages").get());

  // Spoofed userId inside Alice's own path must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("knowledge_nodes").doc("spoof").set(validNodePayload(BOB_UID))
  );
});

function validBackupPayload(uid) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    label: "نقطة استعادة قبل الدرس الثاني",
    notes: "تحتوي على مفاهيم الطاقة الأساسية",
    modelName: "نواة الصفري v1",
    strictZeroMode: true,
    systemPersona: "أجب بدقة وفق المفاهيم المتعلمة.",
    nodeCount: 1,
    sourceCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("BrainBackup: owner can create/list/delete snapshots & subcollections; others and unauth denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const backupRef = aliceDb.collection("users").doc(ALICE_UID).collection("brain_backups").doc("bk_1");
  await assertSucceeds(backupRef.set(validBackupPayload(ALICE_UID)));
  await assertSucceeds(backupRef.collection("nodes").doc("n_1").set(validNodePayload(ALICE_UID)));
  await assertSucceeds(backupRef.collection("sources").doc("s_1").set(validSourcePayload(ALICE_UID)));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("brain_backups").get());
  await assertSucceeds(backupRef.collection("nodes").get());
  await assertSucceeds(backupRef.collection("sources").get());

  // Cross-user and unauth access must fail
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("brain_backups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("brain_backups").doc("bk_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("brain_backups").doc("bk_1").collection("nodes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("brain_backups").doc("bk_1").delete());

  // Snapshots are immutable
  await assertFails(backupRef.update({ label: "Modified", updatedAt: new Date(Date.now() - 500) }));

  // Owner delete succeeds
  await assertSucceeds(backupRef.collection("nodes").doc("n_1").delete());
  await assertSucceeds(backupRef.collection("sources").doc("s_1").delete());
  await assertSucceeds(backupRef.delete());
});

