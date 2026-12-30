const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "pengurus_001";
const MEMBER_UID = "anggota_002";
const OUTSIDER_UID = "outsider_003";
const WORKSPACE_ID = "ws_arisan_rt05";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function nowPast() {
  return new Date(Date.now() - 2000);
}

async function seedWorkspace() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowPast();
    await db.collection("workspaces").doc(WORKSPACE_ID).set({
      name: "Arisan Warga RT 05",
      description: "Arisan & silaturahmi bulanan",
      inviteCode: "RT052026",
      meetingSchedule: "Minggu ke-1, 16:00 WIB",
      meetingLocation: "Balai Warga Blok C",
      arisanAmount: 100000,
      currentRound: 3,
      ownerId: ADMIN_UID,
      ownerName: "Bu Sari",
      memberUids: [ADMIN_UID, MEMBER_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("invite_codes").doc("RT052026").set({
      workspaceId: WORKSPACE_ID,
      workspaceName: "Arisan Warga RT 05",
      ownerId: ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write workspaces or users", async () => {
  await seedWorkspace();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(unauth.collection("workspaces").get());
  await assertFails(unauth.collection("users").doc(ADMIN_UID).get());
  await assertFails(unauth.collection("invite_codes").doc("RT052026").get());
});

test("User profile PII isolation and role escalation prevention", async () => {
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = nowPast();

  // Member can create profile with role anggota
  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Budi Santoso",
      email: "budi@example.com",
      role: "anggota",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-assign pengurus role
  await assertFails(
    outsiderDb.collection("users").doc(OUTSIDER_UID).set({
      userId: OUTSIDER_UID,
      displayName: "Hacker",
      role: "pengurus",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot escalate existing role
  await assertFails(
    memberDb.collection("users").doc(MEMBER_UID).update({
      role: "pengurus",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider cannot read member PII
  await assertFails(outsiderDb.collection("users").doc(MEMBER_UID).get());
  await assertFails(outsiderDb.collection("users").get());
});

test("Bootstrapped admin email requires email_verified == true", async () => {
  const unverified = testEnv
    .authenticatedContext("spoof_uid", {
      email: "sigandem@gmail.com",
      email_verified: false,
    })
    .firestore();
  const verified = testEnv
    .authenticatedContext("admin_uid", {
      email: "sigandem@gmail.com",
      email_verified: true,
    })
    .firestore();
  const ts = nowPast();

  await assertFails(
    unverified.collection("admins").doc("spoof_uid").set({
      userId: "spoof_uid",
      email: "sigandem@gmail.com",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    verified.collection("admins").doc("admin_uid").set({
      userId: "admin_uid",
      email: "sigandem@gmail.com",
      createdAt: ts,
    })
  );
});

test("Workspace & shared subcollections allow aligned queries and block outsiders", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = nowPast();

  // Admin creates member & transaction & rejects @DocumentId id key
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("members")
      .doc("m_1")
      .set({
        ownerId: ADMIN_UID,
        memberUids: [ADMIN_UID, MEMBER_UID],
        name: "Ibu Dewi",
        role: "anggota",
        slotNumber: 1,
        winCount: 0,
        wonCurrentCycle: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertFails(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("members")
      .doc("m_bad")
      .set({
        id: "m_bad",
        ownerId: ADMIN_UID,
        memberUids: [ADMIN_UID, MEMBER_UID],
        name: "Bad",
        role: "anggota",
        slotNumber: 2,
        winCount: 0,
        wonCurrentCycle: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Member cannot add or modify transactions
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc("tx_fake")
      .set({
        ownerId: ADMIN_UID,
        memberUids: [ADMIN_UID, MEMBER_UID],
        txType: "pemasukan",
        categoryName: "Arisan",
        description: "Fake tx",
        amount: 50000,
        recordedByName: "Budi",
        dateLabel: "28 Des 2026",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject future timestamp
  await assertFails(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc("tx_future")
      .set({
        ownerId: ADMIN_UID,
        memberUids: [ADMIN_UID, MEMBER_UID],
        txType: "pemasukan",
        categoryName: "Arisan",
        description: "Future",
        amount: 100000,
        recordedByName: "Bu Sari",
        dateLabel: "28 Des 2026",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Aligned array-contains query succeeds for member & fails unfiltered
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  await assertFails(memberDb.collection("workspaces").get());
  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  await assertFails(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("members")
      .get()
  );

  // Outsider cannot read workspace or invite code list
  await assertFails(outsiderDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(outsiderDb.collection("invite_codes").get());
  await assertSucceeds(outsiderDb.collection("invite_codes").doc("RT052026").get());
});

test("Chat threads and messages are private to member and pengurus", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("chat_threads")
      .doc(MEMBER_UID)
      .set({
        memberUid: MEMBER_UID,
        ownerId: ADMIN_UID,
        memberName: "Budi Santoso",
        lastMessage: "Halo pengurus",
        unreadForAdmin: 1,
        unreadForMember: 0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("chat_threads")
      .doc(MEMBER_UID)
      .collection("messages")
      .doc("msg_1")
      .set({
        memberUid: MEMBER_UID,
        ownerId: ADMIN_UID,
        senderUid: MEMBER_UID,
        senderName: "Budi Santoso",
        senderRole: "anggota",
        text: "Halo pengurus, iuran bulan ini sudah saya transfer.",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("chat_threads")
      .doc(MEMBER_UID)
      .collection("messages")
      .where("ownerId", "==", ADMIN_UID)
      .get()
  );

  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("chat_threads")
      .doc(MEMBER_UID)
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("chat_threads")
      .doc(MEMBER_UID)
      .collection("messages")
      .doc("msg_1")
      .get()
  );
});

test("DrawRecord receipt status can be updated by owner and blocked for member", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = nowPast();
  const drawRef = adminDb
    .collection("workspaces")
    .doc(WORKSPACE_ID)
    .collection("draws")
    .doc("draw_1");

  await assertSucceeds(
    drawRef.set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      roundNumber: 1,
      winnerMemberId: "m_1",
      winnerName: "Ibu Dewi",
      prizeAmount: 500000,
      dateLabel: "29 Des 2026",
      receivedByWinner: false,
      receivedAmount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    drawRef.update({
      receivedByWinner: true,
      receivedAmount: 500000,
      receivedDateLabel: "29 Des 2026",
      receivedNote: "Diterima saat pertemuan di rumah Ibu Dewi",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    memberDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("draws")
      .doc("draw_1")
      .update({
        receivedByWinner: false,
        updatedAt: new Date(Date.now() - 200),
      })
  );
});
