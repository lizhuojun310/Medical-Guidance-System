const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_patient_01";
const BOB_UID = "bob_patient_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validProfilePayload(userId) {
  const ts = pastDate(10000);
  return {
    userId,
    patientName: "林晓明",
    gender: "男",
    age: 32,
    phone: "138****6210",
    medicareCardNo: "3101****8821",
    allergyInfo: "青霉素过敏",
    starterSeeded: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAppointmentPayload(userId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId,
    ticketNumber: "A024",
    patientName: "林晓明",
    departmentId: "cardiology",
    departmentName: "心内科",
    doctorId: "dr_wang",
    doctorName: "王雅琳",
    doctorTitle: "主任医师",
    visitDate: "2026-12-30",
    timeSlot: "09:00-09:30",
    roomLocation: "门诊楼 3层 302诊室",
    fee: 50,
    status: "WAITING",
    symptomNote: "偶发胸闷气短三天",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validRecordPayload(userId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId,
    recordNumber: "EMR-2026-0108",
    appointmentId: "appt_01",
    patientName: "林晓明",
    departmentName: "心内科",
    doctorName: "王雅琳",
    doctorTitle: "主任医师",
    visitDate: "2026-12-28",
    chiefComplaint: "活动后胸闷伴轻微心悸3天",
    diagnosis: "窦性心动过速（轻度）",
    examinationSummary: "心电图提示窦性心律，心率104次/分，无明显ST段改变。",
    treatmentAdvice: "注意休息，避免熬夜与咖啡因，2周后心内科复诊。",
    vitalsSummary: "血压 122/78 mmHg · 心率 92 次/分 · 体温 36.6℃",
    prescriptions: [
      {
        name: "琥珀酸美托洛尔缓释片",
        dosage: "47.5mg",
        frequency: "每日1次",
        duration: "14天",
        price: 38.5,
      },
    ],
    recordType: "OUTPATIENT",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validBillPayload(userId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId,
    billNumber: "BILL-20261229-001",
    appointmentId: "appt_01",
    title: "心内科专家挂号费",
    category: "REGISTRATION",
    departmentName: "心内科",
    doctorName: "王雅琳",
    items: [
      {
        name: "主任医师门诊挂号费",
        spec: "次",
        unitPrice: 50,
        quantity: 1,
      },
    ],
    totalAmount: 50,
    insuranceCovered: 35,
    patientPayAmount: 15,
    status: "UNPAID",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any patient data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("appointments").get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("appointments")
      .doc("appt_1")
      .set(validAppointmentPayload(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("records").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("bills").get()
  );
});

test("Cross-user isolation blocks reading and writing another patient's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("appointments")
      .doc("bob_appt")
      .set(validAppointmentPayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("records")
      .doc("bob_rec")
      .set(validRecordPayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("bills")
      .doc("bob_bill")
      .set(validBillPayload(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertFails(alice.collection("users").get());
  await assertFails(
    alice.collection("users").doc(BOB_UID).collection("appointments").get()
  );
  await assertFails(
    alice
      .collection("users")
      .doc(BOB_UID)
      .collection("appointments")
      .doc("bob_appt")
      .get()
  );
  await assertFails(
    alice.collection("users").doc(BOB_UID).collection("records").doc("bob_rec").get()
  );
  await assertFails(
    alice
      .collection("users")
      .doc(BOB_UID)
      .collection("bills")
      .doc("bob_bill")
      .update({
        status: "PAID",
        paymentMethod: "WECHAT",
        paidAt: pastDate(1000),
        updatedAt: pastDate(1000),
      })
  );
});

test("Patient profile create, update, and extra-field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    profileRef.update({
      patientName: "林晓宇",
      age: 33,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      age: 34,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Appointments support valid lifecycle transitions and terminal state locking", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection("users").doc(ALICE_UID).collection("appointments");

  // Empty subcollection list query succeeds
  await assertSucceeds(col.get());

  // Valid create (NO `id` field)
  await assertSucceeds(col.doc("appt_1").set(validAppointmentPayload(ALICE_UID)));

  // Reject create containing @DocumentId `id` field
  await assertFails(
    col.doc("appt_bad_id").set({
      id: "appt_bad_id",
      ...validAppointmentPayload(ALICE_UID),
    })
  );

  // Valid symptom note edit (non-empty and cleared empty string)
  await assertSucceeds(
    col.doc("appt_1").update({
      symptomNote: "昨日仍有轻微头晕",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    col.doc("appt_1").update({
      symptomNote: "",
      updatedAt: pastDate(1800),
    })
  );

  // Reject oversized symptom note (> 300 chars)
  await assertFails(
    col.doc("appt_1").update({
      symptomNote: "症".repeat(301),
      updatedAt: pastDate(1700),
    })
  );

  // Valid transition WAITING -> IN_PROGRESS -> COMPLETED
  await assertSucceeds(
    col.doc("appt_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    col.doc("appt_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: cannot reopen COMPLETED appointment
  await assertFails(
    col.doc("appt_1").update({
      status: "WAITING",
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    col.doc("appt_2").set(validAppointmentPayload(ALICE_UID)).then(() =>
      col.doc("appt_2").update({
        createdAt: pastDate(100),
        updatedAt: pastDate(100),
      })
    )
  );
});

test("Medical records support create, list, update, and validation guards", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection("users").doc(ALICE_UID).collection("records");

  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("rec_1").set(validRecordPayload(ALICE_UID)));
  await assertSucceeds(
    col.doc("rec_1").update({
      chiefComplaint: "心悸症状明显缓解，偶有早搏",
      diagnosis: "窦性心动过速（已缓解）",
      examinationSummary: "复查动态心电图，平均心率78次/分。",
      treatmentAdvice: "保持规律作息，无需加药。",
      vitalsSummary: "血压 118/76 mmHg · 心率 76 次/分 · 体温 36.5℃",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid recordType enum rejected
  await assertFails(
    col
      .doc("rec_bad")
      .set(validRecordPayload(ALICE_UID, { recordType: "UNKNOWN_TYPE" }))
  );

  // Oversized diagnosis rejected
  await assertFails(
    col
      .doc("rec_huge")
      .set(validRecordPayload(ALICE_UID, { diagnosis: "痛".repeat(250) }))
  );

  // Cross-user delete fails
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("records").doc("rec_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(col.doc("rec_1").delete());
});

test("Bills enforce amount integrity, payment transition, and terminal state lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = alice.collection("users").doc(ALICE_UID).collection("bills");

  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("bill_1").set(validBillPayload(ALICE_UID)));

  // Reject tampering with patientPayAmount on update
  await assertFails(
    col.doc("bill_1").update({
      patientPayAmount: 0,
      updatedAt: pastDate(2000),
    })
  );

  // Reject paying without paymentMethod
  await assertFails(
    col.doc("bill_1").update({
      status: "PAID",
      paidAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Valid payment transition
  await assertSucceeds(
    col.doc("bill_1").update({
      status: "PAID",
      paymentMethod: "MEDICARE",
      paidAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: PAID bill cannot be changed back to UNPAID or REFUNDED
  await assertFails(
    col.doc("bill_1").update({
      status: "UNPAID",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    col.doc("bill_1").update({
      status: "REFUNDED",
      updatedAt: pastDate(500),
    })
  );
});
