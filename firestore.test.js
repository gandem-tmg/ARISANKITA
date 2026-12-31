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

  // Owner can update displayName, phone, and photoUrl
  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).update({
      displayName: "Budi S.",
      phone: "08123456789",
      photoUrl: "https://lh3.googleusercontent.com/a/example-photo",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Outsider cannot update member profile
  await assertFails(
    outsiderDb.collection("users").doc(MEMBER_UID).update({
      photoUrl: "https://evil.example.com/p.png",
      updatedAt: new Date(Date.now() - 500),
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

test("Workspace iconUrl can be updated by owner and blocked for member", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).update({
      iconUrl: "file:///data/user/0/com.aistudio.arisankita.krmqvx/files/group_icon_1.jpg",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    memberDb.collection("workspaces").doc(WORKSPACE_ID).update({
      iconUrl: "file:///hacked.jpg",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Member can self-claim multiple unclaimed names and cannot hijack others", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = nowPast();
  const membersCol = adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("members");

  await assertSucceeds(membersCol.doc("m_a").set({
    ownerId: ADMIN_UID,
    memberUids: [ADMIN_UID, MEMBER_UID],
    name: "Budi",
    role: "anggota",
    slotNumber: 1,
    winCount: 0,
    wonCurrentCycle: false,
    linkedUid: "",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(membersCol.doc("m_b").set({
    ownerId: ADMIN_UID,
    memberUids: [ADMIN_UID, MEMBER_UID],
    name: "Siti (Istri Budi)",
    role: "anggota",
    slotNumber: 2,
    winCount: 0,
    wonCurrentCycle: false,
    linkedUid: "",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(membersCol.doc("m_other").set({
    ownerId: ADMIN_UID,
    memberUids: [ADMIN_UID, MEMBER_UID],
    name: "Pak Joko",
    role: "anggota",
    slotNumber: 3,
    winCount: 0,
    wonCurrentCycle: false,
    linkedUid: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  const memberMembersCol = memberDb.collection("workspaces").doc(WORKSPACE_ID).collection("members");
  // Can claim 2 unclaimed members to own UID
  await assertSucceeds(memberMembersCol.doc("m_a").update({
    linkedUid: MEMBER_UID,
    updatedAt: new Date(Date.now() - 400),
  }));
  await assertSucceeds(memberMembersCol.doc("m_b").update({
    linkedUid: MEMBER_UID,
    updatedAt: new Date(Date.now() - 350),
  }));
  // Can unclaim own member
  await assertSucceeds(memberMembersCol.doc("m_b").update({
    linkedUid: "",
    updatedAt: new Date(Date.now() - 300),
  }));
  // Cannot hijack someone else's claimed member
  await assertFails(memberMembersCol.doc("m_other").update({
    linkedUid: MEMBER_UID,
    updatedAt: new Date(Date.now() - 250),
  }));
  // Cannot modify role while claiming
  await assertFails(memberMembersCol.doc("m_a").update({
    role: "pengurus",
    updatedAt: new Date(Date.now() - 200),
  }));
  // Outsider cannot claim
  await assertFails(
    outsiderDb.collection("workspaces").doc(WORKSPACE_ID).collection("members").doc("m_b").update({
      linkedUid: OUTSIDER_UID,
      updatedAt: new Date(Date.now() - 150),
    })
  );
});

test("Activity notifications can be created by owner and read by members", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("notifications").doc("n_1").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      notifType: "peminjaman",
      title: "Peminjaman Dana Sosial",
      body: "Pak Ahmad meminjam Rp 500.000 dari Dana Sosial.",
      amount: 500000,
      dateLabel: "29 Des 2026",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    memberDb.collection("workspaces").doc(WORKSPACE_ID).collection("notifications")
      .where("memberUids", "array-contains", MEMBER_UID).get()
  );
  await assertFails(
    memberDb.collection("workspaces").doc(WORKSPACE_ID).collection("notifications").doc("n_fake").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      notifType: "info",
      title: "Fake",
      body: "Fake",
      dateLabel: "29 Des 2026",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    outsiderDb.collection("workspaces").doc(WORKSPACE_ID).collection("notifications").doc("n_1").get()
  );
});

test("Member loans and repayments enforce remainingAmount math and owner permissions", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = nowPast();
  const loanRef = adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("loans").doc("loan_1");

  await assertSucceeds(
    loanRef.set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberId: "m_1",
      memberName: "Budi",
      categoryName: "Dana Sosial",
      principalAmount: 500000,
      returnedAmount: 0,
      remainingAmount: 500000,
      status: "aktif",
      note: "Biaya berobat",
      dateLabel: "29 Des 2026",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial repayment succeeds
  await assertSucceeds(
    loanRef.update({
      returnedAmount: 200000,
      remainingAmount: 300000,
      status: "aktif",
      lastReturnDateLabel: "30 Des 2026",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Inconsistent remainingAmount fails
  await assertFails(
    loanRef.update({
      returnedAmount: 500000,
      remainingAmount: 100000,
      status: "lunas",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Member cannot alter loan record
  await assertFails(
    memberDb.collection("workspaces").doc(WORKSPACE_ID).collection("loans").doc("loan_1").update({
      returnedAmount: 500000,
      remainingAmount: 0,
      status: "lunas",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("User joins workspace as group member only and must claim a pre-arranged name to join arisan", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const wsRef = outsiderDb.collection("workspaces").doc(WORKSPACE_ID);
  const ts = nowPast();

  // Admin creates a pre-arranged unclaimed member slot before outsider joins
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("members")
      .doc("m_pre")
      .set({
        ownerId: ADMIN_UID,
        memberUids: [ADMIN_UID, MEMBER_UID],
        name: "Pak Agus",
        contactLabel: "Blok D-01",
        role: "anggota",
        slotNumber: 3,
        winCount: 0,
        wonCurrentCycle: false,
        joinArisan: true,
        linkedUid: "",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cannot add someone else or modify name during self-join
  await assertFails(
    wsRef.update({
      memberUids: [ADMIN_UID, MEMBER_UID, "fake_other_uid"],
      updatedAt: ts,
    })
  );
  await assertFails(
    wsRef.update({
      name: "Hijacked Group",
      memberUids: [ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: ts,
    })
  );

  // Valid self-join into group succeeds
  await assertSucceeds(
    wsRef.update({
      memberUids: [ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: ts,
    })
  );

  // Joined group member CANNOT create their own arisan member slot (must be arranged by pengurus)
  await assertFails(
    wsRef.collection("members").doc(OUTSIDER_UID).set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      name: "Pak Agus",
      contactLabel: "Blok D-01",
      role: "anggota",
      slotNumber: 3,
      winCount: 0,
      wonCurrentCycle: false,
      linkedUid: OUTSIDER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Joined group member can list pre-arranged members via ownerId and self-append UID to memberUids
  await assertSucceeds(
    wsRef.collection("members").where("ownerId", "==", ADMIN_UID).get()
  );
  await assertSucceeds(
    wsRef.collection("members").doc("m_pre").update({
      memberUids: [ADMIN_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Cannot alter name/role when appending memberUids
  await assertFails(
    wsRef.collection("members").doc("m_pre").update({
      name: "Hijacked Name",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Joined group member can claim the pre-arranged arisan name
  await assertSucceeds(
    wsRef.collection("members").doc("m_pre").update({
      linkedUid: OUTSIDER_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Inactive invite code blocks self-join
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("invite_codes").doc("RT052026").update({ active: false });
  });
  const secondOutsiderDb = testEnv.authenticatedContext("outsider_004").firestore();
  await assertFails(
    secondOutsiderDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, MEMBER_UID, OUTSIDER_UID, "outsider_004"],
      updatedAt: ts,
    })
  );
});

test("DuesCategory entryMode treasurer_total is allowed for owner and rejects invalid values", async () => {
  await seedWorkspace();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ts = nowPast();
  const catsCol = adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("dues_categories");

  await assertSucceeds(
    catsCol.doc("cat_infaq").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Kotak Infaq",
      defaultAmount: 0,
      customAmount: true,
      entryMode: "treasurer_total",
      mandatory: false,
      categoryType: "sosial",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    catsCol.doc("cat_bad").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Invalid Mode",
      defaultAmount: 0,
      customAmount: true,
      entryMode: "unknown_mode",
      mandatory: false,
      categoryType: "sosial",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    memberDb.collection("workspaces").doc(WORKSPACE_ID).collection("dues_categories").doc("cat_hack").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Unauthorized Cat",
      defaultAmount: 0,
      customAmount: true,
      entryMode: "treasurer_total",
      mandatory: false,
      categoryType: "kas",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
