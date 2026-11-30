const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_alice";
const STUDENT_B = "student_bob";
const TEACHER_UID = "teacher_robert";
const PARENT_UID = "parent_kiiza";
const ADMIN_UID = "admin_tumdevy";
const ADMIN_EMAIL = "tumdevy@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);
const ts = () => new Date();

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

function baseUser(uid, role, extras = {}) {
  return {
    userId: uid,
    displayName: "Test User",
    email: `${uid}@example.com`,
    role,
    grade: "Senior 4",
    schoolPayCode: "12345",
    phone: "+256700000000",
    assignedSubject: "Physics",
    linkedChildren: [],
    isBlocked: false,
    schoolCode: "BHSS_NAKASEKE",
    createdAt: ts(),
    updatedAt: ts(),
    ...extras,
  };
}

test("Unauthenticated user cannot read or list any school collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("study_resources").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_A).get());
  await assertFails(unauthDb.collection("quiz_attempts").where("studentUid", "==", STUDENT_A).get());
});

test("Student can register as LEARNER, cannot self-assign ADMIN or TEACHER without valid invite", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A, { email: "alice@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER")));
  await assertFails(aliceDb.collection("users").doc(STUDENT_A + "_admin").set(baseUser(STUDENT_A + "_admin", "ADMIN")));
  await assertFails(aliceDb.collection("users").doc(STUDENT_A + "_teach").set(baseUser(STUDENT_A + "_teach", "TEACHER", { inviteCode: "FAKE-CODE" })));
});

test("Email spoofing test: unverified tumdevy@gmail.com cannot bypass admin rule", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").doc("spoof_uid").set(baseUser("spoof_uid", "ADMIN", { email: ADMIN_EMAIL })));
});

test("Bootstrapped verified admin can create Admin profile and Teacher invite code; Teacher can onboard with invite code", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL })));
  await assertSucceeds(adminDb.collection("invites").doc("BHSS-TEACH-2026").set({
    role: "TEACHER",
    label: "Physics Dept",
    active: true,
    createdByUid: ADMIN_UID,
    schoolCode: "BHSS_NAKASEKE",
    createdAt: ts(),
  }));

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "robert@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_UID).set(
      baseUser(TEACHER_UID, "TEACHER", { displayName: "Teacher Robert", inviteCode: "BHSS-TEACH-2026" })
    )
  );
});

test("Shadow update test: user cannot mutate role or isBlocked or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER")));
  await assertFails(aliceDb.collection("users").doc(STUDENT_A).update({ role: "TEACHER", updatedAt: ts() }));
  await assertFails(aliceDb.collection("users").doc(STUDENT_A).update({ isBlocked: true, updatedAt: ts() }));
  await assertFails(aliceDb.collection("users").doc(STUDENT_A).update({ displayName: "Alice New", ghostField: true, updatedAt: ts() }));
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).update({ displayName: "Alice New", updatedAt: ts() }));
});

test("PII isolation: Student B cannot read Student A private user doc or quiz attempts", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER", { displayName: "Alice" }));
    await db.collection("users").doc(STUDENT_B).set(baseUser(STUDENT_B, "LEARNER", { displayName: "Bob" }));
    await db.collection("quiz_attempts").doc("att_1").set({
      studentUid: STUDENT_A,
      studentName: "Alice",
      quizId: "q1",
      quizTitle: "Physics",
      subject: "Physics",
      grade: "Senior 4",
      score: 3,
      totalQuestions: 3,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
    });
  });

  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  await assertFails(bobDb.collection("users").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("quiz_attempts").doc("att_1").get());
  await assertFails(bobDb.collection("quiz_attempts").where("studentUid", "==", STUDENT_A).get());

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  await assertSucceeds(aliceDb.collection("quiz_attempts").where("studentUid", "==", STUDENT_A).get());
});

test("Role permissions: Students cannot publish study_resources or attendance, Teachers can", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER"));
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER"));
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  await assertFails(aliceDb.collection("study_resources").doc("res_1").set({
    title: "Unauthorized Note",
    subject: "Physics",
    grade: "Senior 4",
    content: "Body",
    estimatedReadTime: "5 mins",
    authorUid: STUDENT_A,
    authorName: "Alice",
    schoolCode: "BHSS_NAKASEKE",
    createdAt: ts(),
    updatedAt: ts(),
  }));

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  await assertSucceeds(teacherDb.collection("study_resources").doc("res_1").set({
    title: "Authorized Physics Note",
    subject: "Physics",
    grade: "Senior 4",
    content: "Full electronics notes",
    estimatedReadTime: "8 mins",
    authorUid: TEACHER_UID,
    authorName: "Teacher Robert",
    schoolCode: "BHSS_NAKASEKE",
    createdAt: ts(),
    updatedAt: ts(),
  }));
  await assertSucceeds(aliceDb.collection("study_resources").where("schoolCode", "==", "BHSS_NAKASEKE").get());
});

test("Direct messages are strictly isolated to the two participants", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("direct_messages").doc("dm_1").set({
      senderUid: PARENT_UID,
      senderName: "Kiiza James",
      receiverUid: TEACHER_UID,
      receiverName: "Teacher Robert",
      participantUids: [PARENT_UID, TEACHER_UID],
      text: "Hello Teacher",
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  await assertFails(aliceDb.collection("direct_messages").doc("dm_1").get());
  await assertFails(aliceDb.collection("direct_messages").where("participantUids", "array-contains", PARENT_UID).get());

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  await assertSucceeds(teacherDb.collection("direct_messages").where("participantUids", "array-contains", TEACHER_UID).get());
});

test("Gallery upload is Admin-only: Learners and Teachers are viewers only", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER"));
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER"));
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
  });

  const payload = (uid, name) => ({
    imageUrl: "data:image/jpeg;base64,/9j/4AAQ",
    description: "Campus photo",
    uploadedByUid: uid,
    uploadedBy: name,
    schoolCode: "BHSS_NAKASEKE",
    createdAt: ts(),
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(aliceDb.collection("gallery_media").doc("gal_1").set(payload(STUDENT_A, "Alice")));
  await assertFails(teacherDb.collection("gallery_media").doc("gal_2").set(payload(TEACHER_UID, "Teacher Robert")));
  await assertSucceeds(adminDb.collection("gallery_media").doc("gal_3").set(payload(ADMIN_UID, "Admin")));
  await assertSucceeds(aliceDb.collection("gallery_media").where("schoolCode", "==", "BHSS_NAKASEKE").get());
});

test("Teacher cannot self-reassign attached subjects or classes; Admin can", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TEACHER_UID).set(
      baseUser(TEACHER_UID, "TEACHER", {
        assignedSubject: "Physics",
        assignedSubjects: ["Physics"],
        assignedClasses: ["Senior 4"],
        grade: "Senior 4",
      })
    );
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
  });

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_UID).update({
      assignedSubjects: ["Mathematics", "Biology"],
      updatedAt: ts(),
    })
  );
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_UID).update({
      grade: "Senior 6",
      updatedAt: ts(),
    })
  );

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(TEACHER_UID).update({
      assignedSubjects: ["Physics", "Mathematics"],
      assignedClasses: ["Senior 3", "Senior 4"],
      updatedAt: ts(),
    })
  );
});

test("Live participant teacher-mute prevents student from unmuting self", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER"));
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER"));
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("live_participants").doc(STUDENT_A).set({
      userId: STUDENT_A,
      sessionId: "active_live_class",
      displayName: "Alice",
      role: "LEARNER",
      audioMuted: false,
      videoMuted: true,
      screenSharing: false,
      mutedByTeacher: false,
      joined: true,
      schoolCode: "BHSS_NAKASEKE",
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    teacherDb.collection("live_participants").doc(STUDENT_A).update({
      audioMuted: true,
      mutedByTeacher: true,
      updatedAt: ts(),
    })
  );

  // Student cannot unmute themselves while mutedByTeacher is true or clear mutedByTeacher
  await assertFails(
    aliceDb.collection("live_participants").doc(STUDENT_A).update({
      audioMuted: false,
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("live_participants").doc(STUDENT_A).update({
      mutedByTeacher: false,
      audioMuted: false,
      updatedAt: ts(),
    })
  );
});

test("Parent learner linking requires Admin approval via parent_link_requests", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER", { displayName: "Alice" }));
    await db.collection("school_directory").doc(STUDENT_A).set({
      userId: STUDENT_A,
      displayName: "Alice",
      role: "LEARNER",
      grade: "Senior 4",
      assignedSubject: "",
      points: 0,
      badges: [],
      isBlocked: false,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
      updatedAt: ts(),
    });
    await db.collection("quiz_attempts").doc("att_alice").set({
      studentUid: STUDENT_A,
      studentName: "Alice",
      quizId: "q1",
      quizTitle: "Math Quiz",
      subject: "Mathematics",
      grade: "Senior 4",
      score: 4,
      totalQuestions: 5,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
    });
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Parent cannot self-attach linkedChildren on signup or update
  await assertFails(parentDb.collection("users").doc(PARENT_UID).set(baseUser(PARENT_UID, "PARENT", { linkedChildren: ["Alice"] })));
  await assertSucceeds(parentDb.collection("users").doc(PARENT_UID).set(baseUser(PARENT_UID, "PARENT", { linkedChildren: [] })));
  await assertFails(parentDb.collection("users").doc(PARENT_UID).update({ linkedChildren: ["Alice"], updatedAt: ts() }));

  // Parent cannot read Alice's quiz_attempts before Admin attaches Alice
  await assertFails(parentDb.collection("quiz_attempts").where("studentName", "==", "Alice").get());

  // Parent submits pending link request with slightly misspelled learner name
  await assertSucceeds(
    parentDb.collection("parent_link_requests").doc("plr_1").set({
      parentUid: PARENT_UID,
      parentName: "Parent Kiiza",
      parentEmail: "kiiza@example.com",
      studentName: "Alise",
      studentClass: "Senior 4",
      status: "PENDING",
      reviewedByUid: "",
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Parent cannot self-approve their own request
  await assertFails(
    parentDb.collection("parent_link_requests").doc("plr_1").update({
      status: "APPROVED",
      reviewedByUid: PARENT_UID,
      updatedAt: ts(),
    })
  );

  // Admin cannot approve a non-existent/unregistered student
  await assertFails(
    adminDb.collection("parent_link_requests").doc("plr_1").update({
      status: "APPROVED",
      reviewedByUid: ADMIN_UID,
      matchedStudentUid: "non_existent_student",
      matchedStudentName: "Alise",
      matchedStudentClass: "Senior 4",
      updatedAt: ts(),
    })
  );

  // Admin selects and attaches real registered learner Alice from school_directory
  await assertSucceeds(
    adminDb.collection("parent_link_requests").doc("plr_1").update({
      status: "APPROVED",
      reviewedByUid: ADMIN_UID,
      matchedStudentUid: STUDENT_A,
      matchedStudentName: "Alice",
      matchedStudentClass: "Senior 4",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(PARENT_UID).update({
      linkedChildren: ["Alice"],
      updatedAt: ts(),
    })
  );

  // Now Parent CAN read Alice's quiz attempts
  await assertSucceeds(parentDb.collection("quiz_attempts").where("studentName", "==", "Alice").get());
});

test("Presence updates (isOnline/lastSeenAt) and Admin users listing work safely", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
    await db.collection("users").doc(PARENT_UID).set(baseUser(PARENT_UID, "PARENT", { grade: "Parent", isOnline: false }));
    await db.collection("school_directory").doc(PARENT_UID).set({
      userId: PARENT_UID,
      displayName: "Parent Kiiza",
      role: "PARENT",
      grade: "Parent",
      assignedSubject: "",
      points: 0,
      badges: [],
      isBlocked: false,
      isOnline: false,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Parent can update their own online heartbeat, and cannot escalate role
  await assertSucceeds(
    parentDb.collection("users").doc(PARENT_UID).update({
      isOnline: true,
      lastSeenAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    parentDb.collection("school_directory").doc(PARENT_UID).update({
      isOnline: true,
      lastSeenAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    parentDb.collection("users").doc(PARENT_UID).update({
      isOnline: true,
      role: "ADMIN",
      updatedAt: ts(),
    })
  );

  // Admin can list users collection; Parent cannot list users collection
  await assertSucceeds(adminDb.collection("users").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertFails(parentDb.collection("users").where("schoolCode", "==", "BHSS_NAKASEKE").get());
});

test("School Timetable: Admin can draft/edit/delete Uganda CBC slots; Teachers and Students read-only", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER"));
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER"));
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const slotPayload = (uid) => ({
    grade: "Senior 4",
    dayOfWeek: "Monday",
    dayOrder: 1,
    startTime: "08:00",
    endTime: "08:40",
    periodLabel: "Lesson 1",
    subject: "Mathematics",
    teacherName: "Teacher Robert",
    room: "Senior 4 Classroom",
    slotType: "LESSON",
    schoolCode: "BHSS_NAKASEKE",
    updatedByUid: uid,
    createdAt: ts(),
    updatedAt: ts(),
  });

  // Unauthenticated cannot read or write
  await assertFails(unauthDb.collection("school_timetable").where("schoolCode", "==", "BHSS_NAKASEKE").get());

  // Teacher and Student cannot create timetable slots
  await assertFails(teacherDb.collection("school_timetable").doc("tt_s4_mon_1").set(slotPayload(TEACHER_UID)));
  await assertFails(studentDb.collection("school_timetable").doc("tt_s4_mon_1").set(slotPayload(STUDENT_A)));

  // Admin CAN create, update, and delete
  await assertSucceeds(adminDb.collection("school_timetable").doc("tt_s4_mon_1").set(slotPayload(ADMIN_UID)));
  await assertSucceeds(
    adminDb.collection("school_timetable").doc("tt_s4_mon_1").update({
      subject: "Physics",
      room: "Science Lab 1",
      slotType: "PRACTICAL",
      endTime: "09:20",
      updatedAt: ts(),
    })
  );

  // Teacher and Student CAN read/list the timetable
  await assertSucceeds(teacherDb.collection("school_timetable").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertSucceeds(studentDb.collection("school_timetable").where("schoolCode", "==", "BHSS_NAKASEKE").get());

  // Teacher cannot delete timetable slots; Admin can
  await assertFails(teacherDb.collection("school_timetable").doc("tt_s4_mon_1").delete());
  await assertSucceeds(adminDb.collection("school_timetable").doc("tt_s4_mon_1").delete());
});

test("Live Meet features: session stage/Meet URL, student hand-raise, and student screen share with stageMode", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER"));
    await db.collection("users").doc(STUDENT_A).set(baseUser(STUDENT_A, "LEARNER"));
  });

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();

  // Teacher starts Meet session with Meet URL & stageMode
  await assertSucceeds(
    teacherDb.collection("live_sessions").doc("active_live_class").set({
      isLive: true,
      topic: "Optics & Lenses",
      subject: "Physics",
      grade: "Senior 4",
      teacherUid: TEACHER_UID,
      teacherName: "Teacher Robert",
      quality: "720p (HD)",
      audioMuted: false,
      videoMuted: false,
      screenSharing: false,
      screenShareOwnerUid: "",
      screenShareOwnerName: "",
      sharedScreenImage: "",
      sharedScreenTitle: "",
      muteAllStudents: false,
      meetingUrl: "https://meet.google.com/abc-defg-hij",
      meetingCode: "BHSS-SENI-2026",
      stageMode: "TILES",
      pinnedUid: "",
      sessionNotice: "",
      viewerCount: 1,
      schoolCode: "BHSS_NAKASEKE",
      updatedAt: ts(),
    })
  );

  // Student joins with handRaised field
  await assertSucceeds(
    studentDb.collection("live_participants").doc("active_live_class_" + STUDENT_A).set({
      userId: STUDENT_A,
      sessionId: "active_live_class",
      displayName: "Alice",
      role: "LEARNER",
      audioMuted: true,
      videoMuted: false,
      screenSharing: false,
      mutedByTeacher: false,
      handRaised: true,
      handRaisedAtMs: 123456,
      joined: true,
      schoolCode: "BHSS_NAKASEKE",
      updatedAt: ts(),
    })
  );

  // Student can start screen share updating stageMode to SCREEN, cannot change pinnedUid directly
  await assertFails(
    studentDb.collection("live_sessions").doc("active_live_class").update({
      pinnedUid: STUDENT_A,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    studentDb.collection("live_sessions").doc("active_live_class").update({
      screenSharing: true,
      screenShareOwnerUid: STUDENT_A,
      screenShareOwnerName: "Alice",
      sharedScreenImage: "",
      sharedScreenTitle: "Shared Screen • Alice",
      stageMode: "SCREEN",
      updatedAt: ts(),
    })
  );

  // Teacher lowers student hand and pins speaker
  await assertSucceeds(
    teacherDb.collection("live_participants").doc("active_live_class_" + STUDENT_A).update({
      handRaised: false,
      handRaisedAtMs: 0,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    teacherDb.collection("live_sessions").doc("active_live_class").update({
      pinnedUid: TEACHER_UID,
      updatedAt: ts(),
    })
  );
});

test("Assigned Admin: Admin can assign ADMIN role to attached user, promoted Admin lists invites/role_requests and publishes timetable, head admin protected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set(baseUser(ADMIN_UID, "ADMIN", { email: ADMIN_EMAIL }));
    await db.collection("users").doc(TEACHER_UID).set(baseUser(TEACHER_UID, "TEACHER", { email: "robert@bhss.edu" }));
    await db.collection("school_directory").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      displayName: "Teacher Robert",
      role: "TEACHER",
      grade: "Senior 4",
      assignedSubject: "Physics",
      points: 0,
      badges: [],
      isBlocked: false,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
      updatedAt: ts(),
    });
    await db.collection("invites").doc("BHSS-SCI-2026").set({
      role: "TEACHER",
      label: "Science Dept",
      active: true,
      createdByUid: ADMIN_UID,
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
    });
    await db.collection("role_requests").doc("req_teacher_2").set({
      userId: "req_teacher_2",
      displayName: "Ms. Nabukeera",
      email: "nabukeera@bhss.edu",
      requestedRole: "TEACHER",
      subject: "Biology",
      note: "Biology dept",
      status: "PENDING",
      schoolCode: "BHSS_NAKASEKE",
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const headAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const promotedAdminDb = testEnv.authenticatedContext(TEACHER_UID, { email: "robert@bhss.edu", email_verified: true }).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_A).firestore();

  // Head Admin assigns ADMIN role to Teacher Robert
  await assertSucceeds(
    headAdminDb.collection("users").doc(TEACHER_UID).update({
      role: "ADMIN",
      grade: "All Grades",
      isBlocked: false,
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    headAdminDb.collection("school_directory").doc(TEACHER_UID).update({
      role: "ADMIN",
      grade: "All Grades",
      isBlocked: false,
      updatedAt: ts(),
    })
  );

  // Promoted Admin can list invites, role_requests, users, and write school_timetable
  await assertSucceeds(promotedAdminDb.collection("invites").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertSucceeds(promotedAdminDb.collection("role_requests").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertSucceeds(promotedAdminDb.collection("users").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertSucceeds(
    promotedAdminDb.collection("school_timetable").doc("tt_promoted_1").set({
      grade: "Senior 4",
      dayOfWeek: "Monday",
      dayOrder: 1,
      startTime: "08:00",
      endTime: "08:40",
      periodLabel: "Lesson 1",
      subject: "Mathematics",
      teacherName: "Teacher Robert",
      room: "Senior 4 Classroom",
      slotType: "LESSON",
      schoolCode: "BHSS_NAKASEKE",
      updatedByUid: TEACHER_UID,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Non-admin still cannot list invites or role_requests
  await assertFails(studentDb.collection("invites").where("schoolCode", "==", "BHSS_NAKASEKE").get());
  await assertFails(studentDb.collection("role_requests").where("schoolCode", "==", "BHSS_NAKASEKE").get());

  // Secondary assigned Admin cannot demote, block, or delete the Head Administrator (tumdevy@gmail.com)
  await assertFails(
    promotedAdminDb.collection("users").doc(ADMIN_UID).update({
      role: "LEARNER",
      updatedAt: ts(),
    })
  );
  await assertFails(
    promotedAdminDb.collection("users").doc(ADMIN_UID).update({
      isBlocked: true,
      updatedAt: ts(),
    })
  );
  await assertFails(promotedAdminDb.collection("users").doc(ADMIN_UID).delete());
});

