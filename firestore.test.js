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

function validTransactionPayload(userId, overrides = {}) {
  const now = new Date();
  return {
    userId,
    type: "INCOME",
    dateMillis: 1761480000000,
    year: 2026,
    weekOfYear: 44,
    category: "Downtown Stand",
    categoryType: "POS",
    amount: 850.0,
    grossAmount: 1000.0,
    deductedExpenseAmount: 150.0,
    gorditasSold: 50,
    posId: "pos_1",
    posName: "Downtown Stand",
    posUnitPrice: 20.0,
    linkedExpenseReason: "Napkins and gas refill",
    linkedExpenseId: "exp_sync_1",
    productId: "",
    productName: "",
    productUnit: "",
    productQuantity: 0,
    productUnitPrice: 0,
    paymentStatus: "PAID",
    reason: "POS Sales: Downtown Stand",
    details: "50 gorditas sold @ $20.00",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or list transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});

test("Authenticated user can create and query own transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_1");

  await assertSucceeds(txRef.set(validTransactionPayload(ALICE_UID)));

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .where("userId", "==", ALICE_UID)
      .get()
  );
});

test("Cross-user isolation: Bob cannot read or modify Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_alice")
      .set(validTransactionPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_alice")
      .get()
  );
});

test("Shadow field injection is rejected on transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_shadow");

  await assertFails(
    txRef.set(validTransactionPayload(ALICE_UID, { isVerified: true }))
  );
});

test("Expense paymentStatus can be toggled between PENDING and PAID in either direction", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_inv_1");

  const initialPayload = validTransactionPayload(ALICE_UID, {
    type: "EXPENSE",
    category: "Inversión",
    categoryType: "INVESTMENT",
    productId: "prod_cheese",
    productName: "Queso",
    productUnit: "unidades",
    productQuantity: 6,
    productUnitPrice: 50.0,
    amount: 300.0,
    grossAmount: 300.0,
    deductedExpenseAmount: 0,
    gorditasSold: 0,
    posId: "",
    posName: "",
    posUnitPrice: 0,
    paymentStatus: "PENDING",
  });

  await assertSucceeds(txRef.set(initialPayload));

  // Transition PENDING -> PAID succeeds
  await assertSucceeds(
    txRef.update({
      paymentStatus: "PAID",
      updatedAt: new Date(),
    })
  );

  // Transition PAID -> PENDING also succeeds when editing a record
  await assertSucceeds(
    txRef.update({
      paymentStatus: "PENDING",
      updatedAt: new Date(),
    })
  );
});

test("Point of Sale and InvestmentProduct creation including Spanish units (unidades, litros, paquetes, kg)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();

  const posRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("points_of_sale")
    .doc("pos_central");

  await assertSucceeds(
    posRef.set({
      userId: ALICE_UID,
      name: "Central Market",
      sellingPrice: 18.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Negative sellingPrice fails
  await assertFails(
    posRef.set({
      userId: ALICE_UID,
      name: "Central Market",
      sellingPrice: -5,
      createdAt: now,
      updatedAt: now,
    })
  );

  const unitsToVerify = ["kg", "litros", "paquetes", "unidades", "liters", "packages", "units"];
  for (const unit of unitsToVerify) {
    const prodRef = aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("investment_products")
      .doc(`prod_${unit}`);

    await assertSucceeds(
      prodRef.set({
        userId: ALICE_UID,
        name: `Producto ${unit}`,
        unit,
        pricePerUnit: 42.0,
        category: "Inversión",
        createdAt: now,
        updatedAt: now,
      })
    );

    await assertSucceeds(
      prodRef.update({
        category: "Comida",
        updatedAt: new Date(),
      })
    );
  }

  // Invalid unit fails
  const invalidProdRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("investment_products")
    .doc("prod_invalid");
  await assertFails(
    invalidProdRef.set({
      userId: ALICE_UID,
      name: "Aceite",
      unit: "barrels_invalid",
      pricePerUnit: 42.0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("PaymentPlan and PaymentContribution creation, mark as PAID, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  const planRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_plans")
    .doc("plan_1");

  await assertSucceeds(
    planRef.set({
      userId: ALICE_UID,
      name: "Renta del Local",
      displayLabel: "Renta del Local [ 1 / 1 ]",
      groupId: "grp_1",
      startDateMillis: 1761480000000,
      dueDateMillis: 1762084800000,
      isRecurring: false,
      frequency: "NONE",
      installmentNumber: 1,
      totalInstallments: 1,
      totalAmount: 1200.0,
      paidAmount: 0.0,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's payment plan
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_plans")
      .doc("plan_1")
      .get()
  );

  const contribRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_contributions")
    .doc("contrib_1");

  await assertSucceeds(
    contribRef.set({
      userId: ALICE_UID,
      planId: "plan_1",
      amount: 1200.0,
      dateMillis: 1761480000000,
      note: "Aporte total",
      accountId: "acc_efectivo",
      accountName: "Efectivo",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can mark the completed payment plan as PAID
  await assertSucceeds(
    planRef.update({
      paidAmount: 1200.0,
      status: "PAID",
      paidFromAccountId: "acc_efectivo",
      paidFromAccountName: "Efectivo",
      paidAtMillis: 1761566400000,
      updatedAt: new Date(),
    })
  );
});

test("FinancialAccount and AccountTransfer rules enforce validation and prevent self-transfers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  const accRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("accounts")
    .doc("acc_bbva");

  await assertSucceeds(
    accRef.set({
      userId: ALICE_UID,
      name: "BBVA",
      accountType: "BANK",
      initialBalance: 500.0,
      colorKey: "blue",
      isDefault: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's account
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bbva").get()
  );

  const transferRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("account_transfers")
    .doc("tr_1");

  // Valid transfer between Efectivo and BBVA succeeds
  await assertSucceeds(
    transferRef.set({
      userId: ALICE_UID,
      fromAccountId: "acc_efectivo",
      fromAccountName: "Efectivo",
      toAccountId: "acc_bbva",
      toAccountName: "BBVA",
      amount: 350.0,
      dateMillis: 1761480000000,
      note: "Depósito en cajero",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-transfer (fromAccountId == toAccountId) fails
  const selfTransferRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("account_transfers")
    .doc("tr_self");

  await assertFails(
    selfTransferRef.set({
      userId: ALICE_UID,
      fromAccountId: "acc_bbva",
      fromAccountName: "BBVA",
      toAccountId: "acc_bbva",
      toAccountName: "BBVA",
      amount: 100.0,
      dateMillis: 1761480000000,
      note: "Invalid self transfer",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("GorditaSale rules enforce validation and multi-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  const saleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("gordita_sales")
    .doc("sale_1");

  // Valid GorditaSale creation
  await assertSucceeds(
    saleRef.set({
      userId: ALICE_UID,
      itemName: "Chicharrón",
      quantity: 5,
      price: 22.0,
      timestamp: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's gordita sale
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("gordita_sales").doc("sale_1").get()
  );

  // Alice can update her sale
  await assertSucceeds(
    saleRef.update({
      quantity: 6,
      updatedAt: new Date(),
    })
  );

  // Alice can delete her sale
  await assertSucceeds(
    saleRef.delete()
  );
});

test("ProductionPreset, Employee, and PayrollRecord rules enforce validation and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  const presetRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("production_presets")
    .doc("preset_colo_64");

  await assertSucceeds(
    presetRef.set({
      userId: ALICE_UID,
      pointName: "COLO",
      presentationLabel: "64",
      totalPieces: 64,
      distributionJson: "Rajas:5|Chile:5|Frijoles:5|Prensado:16",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("production_presets").doc("preset_colo_64").get()
  );

  const empRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("employees")
    .doc("emp_1");

  await assertSucceeds(
    empRef.set({
      userId: ALICE_UID,
      name: "María López",
      role: "Cocinera",
      phone: "8711234567",
      baseSalary: 2100.0,
      dailySalary: 350.0,
      paymentFrequency: "WEEKLY",
      assignedPosName: "COLO",
      attendanceJson: "{}",
      isActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const payrollRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payroll_records")
    .doc("pay_1");

  await assertSucceeds(
    payrollRef.set({
      userId: ALICE_UID,
      employeeId: "emp_1",
      employeeName: "María López",
      employeeRole: "Cocinera",
      employeePhone: "8711234567",
      periodLabel: "Semana 45 • 2026",
      year: 2026,
      weekOfYear: 45,
      daysWorked: 6,
      basePay: 2100.0,
      bonusAmount: 200.0,
      deductionAmount: 0.0,
      netAmount: 2300.0,
      status: "PAID",
      notes: "Pago puntual",
      paidAtMillis: 1761480000000,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("PaymentPlanReceipt Base64 creation, hasReceipt update, validation, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const planRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_plans")
    .doc("plan_receipt_1");

  await assertSucceeds(
    planRef.set({
      userId: ALICE_UID,
      name: "Luz CFE",
      displayLabel: "Luz CFE",
      groupId: "grp_cfe",
      startDateMillis: 1761480000000,
      dueDateMillis: 1762084800000,
      isRecurring: false,
      frequency: "NONE",
      installmentNumber: 1,
      totalInstallments: 1,
      totalAmount: 850.0,
      paidAmount: 0.0,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mark as PAID with direct paid account and hasReceipt = true
  await assertSucceeds(
    planRef.update({
      paidAmount: 850.0,
      status: "PAID",
      paidFromAccountId: "paid_direct",
      paidFromAccountName: "Pagado",
      paidAtMillis: 1762084800000,
      hasReceipt: true,
      updatedAt: now,
    })
  );

  const receiptRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_plan_receipts")
    .doc("plan_receipt_1");

  // Unauthenticated cannot read or write receipt
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_plan_receipts")
      .doc("plan_receipt_1")
      .get()
  );

  // Invalid mimeType rejected
  await assertFails(
    receiptRef.set({
      userId: ALICE_UID,
      planId: "plan_receipt_1",
      imageBase64: "dGVzdA==",
      mimeType: "application/pdf",
      width: 800,
      height: 1200,
      sizeBytes: 1024,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mismatched planId rejected
  await assertFails(
    receiptRef.set({
      userId: ALICE_UID,
      planId: "other_plan",
      imageBase64: "dGVzdA==",
      mimeType: "image/jpeg",
      width: 800,
      height: 1200,
      sizeBytes: 1024,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    receiptRef.set({
      userId: ALICE_UID,
      planId: "plan_receipt_1",
      imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/",
      mimeType: "image/jpeg",
      width: 1080,
      height: 1920,
      sizeBytes: 24500,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can read and update receipt
  await assertSucceeds(receiptRef.get());
  await assertSucceeds(
    receiptRef.update({
      imageBase64: "UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=",
      mimeType: "image/webp",
      width: 1200,
      height: 1600,
      sizeBytes: 18400,
      updatedAt: now,
    })
  );

  // Immutable createdAt cannot be changed
  await assertFails(
    receiptRef.update({
      createdAt: new Date(Date.now() - 50000),
      updatedAt: now,
    })
  );

  // Cross-user read/write/delete denied
  const bobReceiptRef = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_plan_receipts")
    .doc("plan_receipt_1");
  await assertFails(bobReceiptRef.get());
  await assertFails(bobReceiptRef.delete());

  // Owner can delete receipt (including non-existent check via batch cleanup)
  await assertSucceeds(receiptRef.delete());
});

test("VehicleRecord and fuel transaction vehicleId rules enforce validation and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  const vehicleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vehicles")
    .doc("veh_aveo_2025");

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Valid create succeeds
  await assertSucceeds(
    vehicleRef.set({
      userId: ALICE_UID,
      make: "Chevrolet",
      model: "Aveo Sedán",
      year: 2025,
      financingName: "SUAUTO",
      linkedPlanKeyword: "suauto",
      linkedPlanGroupId: "",
      imageUrl: "https://upload.wikimedia.org/example.jpg",
      isPrimary: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List own vehicles succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Invalid year rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("veh_bad_year")
      .set({
        userId: ALICE_UID,
        make: "Chevrolet",
        model: "Aveo",
        year: 1800,
        financingName: "",
        linkedPlanKeyword: "",
        linkedPlanGroupId: "",
        imageUrl: "",
        isPrimary: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Shadow field rejected
  await assertFails(
    vehicleRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    vehicleRef.update({
      linkedPlanGroupId: "grp_suauto_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_aveo_2025").get()
  );

  // Fuel transaction with optional vehicleId & vehicleName succeeds
  const fuelTxRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_fuel_1");
  await assertSucceeds(
    fuelTxRef.set(
      validTransactionPayload(ALICE_UID, {
        type: "EXPENSE",
        category: "Transporte",
        categoryType: "CUSTOM",
        reason: "Gasolina",
        amount: 650.0,
        grossAmount: 650.0,
        deductedExpenseAmount: 0,
        gorditasSold: 0,
        posId: "",
        posName: "",
        posUnitPrice: 0,
        linkedExpenseReason: "",
        linkedExpenseId: "",
        vehicleId: "veh_aveo_2025",
        vehicleName: "Chevrolet Aveo Sedán 2025",
      })
    )
  );
  await assertSucceeds(
    fuelTxRef.update({
      vehicleId: "veh_aveo_2025",
      vehicleName: "Aveo 2025",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner can delete vehicle
  await assertSucceeds(vehicleRef.delete());
});

test("AguinaldoContribution rules enforce validation, bounds, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const contribRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("aguinaldo_contributions")
    .doc("agui_1");

  // Valid create succeeds
  await assertSucceeds(
    contribRef.set({
      userId: ALICE_UID,
      employeeId: "emp_1",
      employeeName: "María López",
      year: 2027,
      weekOfYear: 1,
      weeklySalarySnapshot: 2100.0,
      percentageApplied: 10.0,
      amount: 210.0,
      dateMillis: 1798761600000,
      note: "Aporte semana 1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aguinaldo_contributions").get()
  );

  // Zero amount rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("aguinaldo_contributions")
      .doc("agui_bad")
      .set({
        userId: ALICE_UID,
        employeeId: "emp_1",
        employeeName: "María López",
        year: 2027,
        weekOfYear: 2,
        weeklySalarySnapshot: 2100.0,
        percentageApplied: 10.0,
        amount: 0,
        dateMillis: 1798761600000,
        note: "",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Cross-user access denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("aguinaldo_contributions")
      .doc("agui_1")
      .get()
  );

  // Owner can update note/amount and delete
  await assertSucceeds(
    contribRef.update({
      amount: 250.0,
      note: "Ajuste aporte",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(contribRef.delete());
});

test("VaultMasterConfig and VaultAccount rules enforce zero-trust isolation and schema bounds", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const masterRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vault_config")
    .doc("master");

  const validConfig = {
    userId: ALICE_UID,
    kdfSaltBase64: "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    kdfIterations: 210000,
    verifierCiphertextBase64: "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
    verifierIvBase64: "CCCCCCCCCCCCCCCC",
    wrappedVaultKeyBase64: "DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD",
    wrappedVaultKeyIvBase64: "EEEEEEEEEEEEEEEE",
    schemaVersion: 1,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated read/write denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vault_config").doc("master").set(validConfig)
  );

  // Non-'master' document ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault_config").doc("other").set(validConfig)
  );

  // Weak KDF iteration count (< 100000) rejected
  await assertFails(
    masterRef.set({ ...validConfig, kdfIterations: 1000 })
  );

  // Valid master config create succeeds
  await assertSucceeds(masterRef.set(validConfig));

  // Cross-user read/update/delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_config").doc("master").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_config").doc("master").delete()
  );

  // Owner can rotate master key (update wrapped DEK & salt) without mutating createdAt
  await assertSucceeds(
    masterRef.update({
      kdfSaltBase64: "ZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ=",
      wrappedVaultKeyBase64: "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYY",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Tampering with createdAt rejected
  await assertFails(
    masterRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Encrypted VaultAccount tests
  const accRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vault_accounts")
    .doc("acc_gmail_1");

  const validAccount = {
    userId: ALICE_UID,
    encryptedPayloadBase64: "U2FsdGVkX19lbmNyeXB0ZWRfcGF5bG9hZF9kYXRhXzEyMzQ1Njc4OTA=",
    ivBase64: "MTIzNDU2Nzg5MDEy",
    aadVersion: 1,
    createdAt: now,
    updatedAt: now,
  };

  // Extra plaintext fields rejected (hasOnly enforcement)
  await assertFails(
    accRef.set({ ...validAccount, password: "plaintext_forbidden" })
  );

  // Valid encrypted account create succeeds
  await assertSucceeds(accRef.set(validAccount));

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault_accounts").get()
  );

  // Cross-user read & list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_accounts").doc("acc_gmail_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_accounts").get()
  );

  // Owner update with fresh ciphertext & IV succeeds
  await assertSucceeds(
    accRef.update({
      encryptedPayloadBase64: "bmV3X2VuY3J5cHRlZF9wYXlsb2FkX2RhdGFfOTg3NjU0MzIxMA==",
      ivBase64: "OTg3NjU0MzIxMDEy",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(accRef.delete());
  await assertSucceeds(masterRef.delete());
});

test("VaultItem (SAT/IDENTITY/PROPERTY) and VaultFileChunk rules enforce encryption schema and isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const satRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vault_items")
    .doc("sat_marlen");

  const validSatItem = {
    userId: ALICE_UID,
    section: "SAT",
    encryptedPayloadBase64: "U2FsdGVkX19lbmNyeXB0ZWRfc2F0X3Byb2ZpbGVfZGF0YV8xMjM0NTY=",
    ivBase64: "MTIzNDU2Nzg5MDEy",
    aadVersion: 1,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vault_items").doc("sat_marlen").set(validSatItem)
  );

  // Invalid section enum denied
  await assertFails(
    satRef.set({ ...validSatItem, section: "UNKNOWN_BUCKET" })
  );

  // Plaintext password field injection denied
  await assertFails(
    satRef.set({ ...validSatItem, fielPassword: "plaintext_not_allowed" })
  );

  // Valid SAT encrypted item succeeds
  await assertSucceeds(satRef.set(validSatItem));

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_items").doc("sat_marlen").get()
  );

  // Owner update without changing section succeeds
  await assertSucceeds(
    satRef.update({
      encryptedPayloadBase64: "bmV3X2VuY3J5cHRlZF9zYXRfcGF5bG9hZF85ODc2NTQzMjEw",
      ivBase64: "OTg3NjU0MzIxMDEy",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // VaultFileChunk tests (.cer / .key / PDF encrypted chunks)
  const chunkRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vault_files")
    .doc("file_abc123_0");

  const validChunk = {
    userId: ALICE_UID,
    fileId: "file_abc123",
    chunkIndex: 0,
    totalChunks: 1,
    encryptedChunkBase64: "ZW5jcnlwdGVkX2Nlcl9rZXlfYmluYXJ5X2Jsb2JfMTIzNDU2Nzg5MA==",
    ivBase64: "MTIzNDU2Nzg5MDEy",
    aadVersion: 1,
    createdAt: now,
    updatedAt: now,
  };

  // chunkIndex >= totalChunks rejected
  await assertFails(
    chunkRef.set({ ...validChunk, chunkIndex: 1, totalChunks: 1 })
  );

  // Valid encrypted chunk create succeeds
  await assertSucceeds(chunkRef.set(validChunk));

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vault_files").doc("file_abc123_0").get()
  );

  // Owner delete succeeds
  await assertSucceeds(chunkRef.delete());
  await assertSucceeds(satRef.delete());
});

test("PosRouteSale rules enforce GPS bounds, positive quantity, and multi-user isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const saleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("pos_route_sales")
    .doc("pos_sale_1");

  const validSale = {
    userId: ALICE_UID,
    posKey: "JOSUE",
    posName: "Josué",
    dateKey: "2026-12-26",
    quantity: 4,
    unitPrice: 20.0,
    totalAmount: 80.0,
    latitude: 20.6736,
    longitude: -103.344,
    accuracyMeters: 12.5,
    hasGpsFix: true,
    soldAtMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("pos_route_sales").doc("pos_sale_1").set(validSale)
  );

  // Invalid latitude (> 90) denied
  await assertFails(
    saleRef.set({ ...validSale, latitude: 123.45 })
  );

  // Zero quantity denied
  await assertFails(
    saleRef.set({ ...validSale, quantity: 0 })
  );

  // Valid GPS sale succeeds
  await assertSucceeds(saleRef.set(validSale));

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("pos_route_sales").doc("pos_sale_1").get()
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pos_route_sales").get()
  );

  // Owner delete (undo sale) succeeds
  await assertSucceeds(saleRef.delete());
});

test("PosEmployeeAccess and Employee POS scoped sales enforce zero-trust email isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "admin@finflow.mx",
    email_verified: true,
  }).firestore();
  const empUid = "employee_colonia_uid_1";
  const empEmail = "colonia.vendedor@gmail.com";
  const empDb = testEnv.authenticatedContext(empUid, {
    email: empEmail,
    email_verified: true,
  }).firestore();
  const unverifiedEmpDb = testEnv.authenticatedContext("unverified_uid", {
    email: empEmail,
    email_verified: false,
  }).firestore();
  const outsiderDb = testEnv.authenticatedContext(BOB_UID, {
    email: "outsider@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  const accessDoc = {
    ownerUserId: ALICE_UID,
    employeeId: "emp_colonia_1",
    employeeName: "Carlos Colonia",
    employeeEmail: empEmail,
    posKey: "COLONIA",
    posName: "Colonia",
    unitPrice: 20.0,
    assignedDailyPieces: 64,
    assignedDateKey: "2026-12-26",
    isActive: true,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated cannot read or write pos_employee_access
  await assertFails(unauthDb.collection("pos_employee_access").doc(empEmail).set(accessDoc));
  await assertFails(unauthDb.collection("pos_employee_access").doc(empEmail).get());

  // Admin creates employee access record
  await assertSucceeds(adminDb.collection("pos_employee_access").doc(empEmail).set(accessDoc));

  // Admin can list their own employee access records
  await assertSucceeds(
    adminDb.collection("pos_employee_access").where("ownerUserId", "==", ALICE_UID).get()
  );

  // Registered verified employee can get their own access doc
  await assertSucceeds(empDb.collection("pos_employee_access").doc(empEmail).get());

  // Unverified email cannot read employee access doc
  await assertFails(unverifiedEmpDb.collection("pos_employee_access").doc(empEmail).get());

  // Outsider cannot read another employee's access doc or list collection
  await assertFails(outsiderDb.collection("pos_employee_access").doc(empEmail).get());
  await assertFails(outsiderDb.collection("pos_employee_access").get());

  // Employee cannot modify or delete their own access doc
  await assertFails(
    empDb.collection("pos_employee_access").doc(empEmail).update({
      assignedDailyPieces: 999,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(empDb.collection("pos_employee_access").doc(empEmail).delete());

  // Employee can create a valid non-GPS sale strictly for their assigned posKey (COLONIA)
  const validEmpSale = {
    userId: ALICE_UID,
    posKey: "COLONIA",
    posName: "Colonia",
    dateKey: "2026-12-26",
    quantity: 3,
    unitPrice: 20.0,
    totalAmount: 60.0,
    latitude: 0.0,
    longitude: 0.0,
    accuracyMeters: 0.0,
    hasGpsFix: false,
    soldAtMillis: Date.now() - 500,
    recordedByUid: empUid,
    recordedByEmail: empEmail,
    recordedByName: "Carlos Colonia",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_1")
      .set(validEmpSale)
  );

  // Employee CANNOT submit GPS coordinates or hasGpsFix=true
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_gps_bad")
      .set({ ...validEmpSale, hasGpsFix: true, latitude: 20.67, longitude: -103.34 })
  );

  // Employee CANNOT record a sale for another POS (e.g. JOSUE)
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_wrong_pos")
      .set({ ...validEmpSale, posKey: "JOSUE", posName: "Josué" })
  );

  // Employee can list ONLY sales filtered to their own posKey
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .where("posKey", "==", "COLONIA")
      .get()
  );

  // Employee CANNOT list all Admin sales unfiltered or another POS's sales
  await assertFails(
    empDb.collection("users").doc(ALICE_UID).collection("pos_route_sales").get()
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .where("posKey", "==", "JOSUE")
      .get()
  );

  // Employee has ZERO access to Admin private collections (transactions, accounts, vault)
  await assertFails(
    empDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    empDb.collection("users").doc(ALICE_UID).collection("vault_accounts").get()
  );

  // Employee can delete their own recorded sale
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_1")
      .delete()
  );

  // Admin can publish pending payroll banner fields for the employee
  await assertSucceeds(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      hasPendingPayroll: true,
      pendingPayrollAmount: 1850.5,
      pendingPayrollCount: 1,
      pendingPayrollLabel: "Semana 52 • 2026",
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Invalid negative pendingPayrollAmount is rejected
  await assertFails(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      pendingPayrollAmount: -50,
      updatedAt: new Date(Date.now() - 120),
    })
  );

  // Admin updates employee access with lunchPieces configured
  await assertSucceeds(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      lunchPieces: 2,
      updatedAt: new Date(Date.now() - 115),
    })
  );

  // Employee can record a valid $0 Almuerzo deduction entry for their own POS
  const validLunchEntry = {
    userId: ALICE_UID,
    posKey: "COLONIA",
    posName: "Colonia",
    dateKey: "2026-12-26",
    quantity: 2,
    unitPrice: 20.0,
    totalAmount: 0.0,
    latitude: 0.0,
    longitude: 0.0,
    accuracyMeters: 0.0,
    hasGpsFix: false,
    soldAtMillis: Date.now() - 400,
    recordedByUid: empUid,
    recordedByEmail: empEmail,
    recordedByName: "Carlos Colonia",
    lunchEntry: true,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("lunch_colonia_2026-12-26")
      .set(validLunchEntry)
  );

  // Lunch entry with non-zero totalAmount is rejected
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("lunch_colonia_bad_amount")
      .set({ ...validLunchEntry, totalAmount: 40.0 })
  );

  // Normal sale with totalAmount == 0 is still rejected
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("sale_zero_bad")
      .set({ ...validEmpSale, totalAmount: 0.0 })
  );

  // Employee can toggle Almuerzo OFF by deleting their own lunch entry
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("lunch_colonia_2026-12-26")
      .delete()
  );

  // Employee can record a sale with a valid manualDiscount (e.g., $66 subtotal - $1 rounding = $65 collected)
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_discount_ok")
      .set({
        ...validEmpSale,
        quantity: 3,
        unitPrice: 22.0,
        totalAmount: 65.0,
        manualDiscount: 1.0,
      })
  );

  // Negative or oversized manualDiscount is rejected
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_discount_neg")
      .set({ ...validEmpSale, manualDiscount: -2.0 })
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_discount_huge")
      .set({ ...validEmpSale, manualDiscount: 20000.0 })
  );

  // Lunch entry with non-zero manualDiscount is rejected
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("lunch_discount_bad")
      .set({ ...validLunchEntry, manualDiscount: 1.0 })
  );

  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_discount_ok")
      .delete()
  );

  // Employee can close the day early with leftover pieces (dayClosedEntry: true, totalAmount: 0)
  const validDayClosed = {
    ...validEmpSale,
    quantity: 12,
    totalAmount: 0.0,
    dayClosedEntry: true,
  };
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("close_colonia_2026-12-26")
      .set(validDayClosed)
  );

  // Day closed entry with non-zero totalAmount, lunchEntry=true, or non-zero manualDiscount is rejected
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("close_bad_amount")
      .set({ ...validDayClosed, totalAmount: 20.0 })
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("close_bad_combo")
      .set({ ...validDayClosed, lunchEntry: true })
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("close_bad_discount")
      .set({ ...validDayClosed, manualDiscount: 1.0 })
  );

  // Employee can reopen the day by deleting their own dayClosedEntry document
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("close_colonia_2026-12-26")
      .delete()
  );

  // Admin can configure lunchPieces on PointOfSale and invalid negative lunchPieces fails
  const posLunchRef = adminDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("points_of_sale")
    .doc("pos_colonia_lunch");
  await assertSucceeds(
    posLunchRef.set({
      userId: ALICE_UID,
      name: "Colonia",
      sellingPrice: 20.0,
      isActive: true,
      lunchPieces: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    posLunchRef.update({
      lunchPieces: 2,
      updatedAt: new Date(Date.now() - 105),
    })
  );
  await assertFails(
    posLunchRef.update({
      lunchPieces: -1,
      updatedAt: new Date(Date.now() - 102),
    })
  );
  await assertSucceeds(posLunchRef.delete());

  // Admin and active POS employee can create/update their own dailySummaryEntry; wrong POS & employee delete are rejected
  const consolidatedSummary = {
    userId: ALICE_UID,
    posKey: "COLONIA",
    posName: "Colonia",
    dateKey: "2026-12-10",
    quantity: 74,
    unitPrice: 20.0,
    totalAmount: 1478.0,
    manualDiscount: 2.0,
    summaryLunchPieces: 2,
    summaryDayClosed: false,
    summaryLeftoverPieces: 4,
    summarySalesCount: 18,
    summaryDiscountedCount: 1,
    latitude: 0.0,
    longitude: 0.0,
    accuracyMeters: 0.0,
    hasGpsFix: false,
    soldAtMillis: Date.now() - 86400000 * 16,
    recordedByUid: ALICE_UID,
    recordedByEmail: "admin@finflow.mx",
    recordedByName: "Resumen consolidado",
    dailySummaryEntry: true,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("summary_colonia_2026-12-10")
      .set(consolidatedSummary)
  );
  // Employee can create & update their own POS daily summary when unlocked
  const empSummaryRef = empDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("pos_route_sales")
    .doc("summary_colonia_emp_live");
  await assertSucceeds(
    empSummaryRef.set({
      ...consolidatedSummary,
      recordedByUid: empUid,
      recordedByEmail: empEmail,
    })
  );
  await assertSucceeds(
    empSummaryRef.update({
      quantity: 80,
      totalAmount: 1598.0,
      summarySalesCount: 20,
      soldAtMillis: Date.now() - 500,
      updatedAt: new Date(Date.now() - 101),
    })
  );
  // Employee CANNOT delete a daily summary or write one for another POS
  await assertFails(empSummaryRef.delete());
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("summary_other_pos_forbidden")
      .set({
        ...consolidatedSummary,
        posKey: "MERCADO",
        recordedByUid: empUid,
        recordedByEmail: empEmail,
      })
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("summary_colonia_emp_live")
      .delete()
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("summary_colonia_2026-12-10")
      .delete()
  );

  // Employee records a sale today before Admin confirms/locks
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_before_lock")
      .set(validEmpSale)
  );

  // Admin marks today's POS income as confirmedLocked + publishes Admin-edited values
  await assertSucceeds(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      assignedDailyPieces: 70,
      confirmedLocked: true,
      adminOverrideActive: true,
      adminOverrideSoldPieces: 62,
      adminOverrideLunchPieces: 2,
      adminOverrideLeftoverPieces: 6,
      adminOverrideRevenue: 1240.0,
      adminOverrideAtMillis: Date.now() - 100,
      updatedAt: new Date(Date.now() - 101),
    })
  );

  // Once confirmedLocked is true for today, employee CANNOT create new sales or delete today's sales
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_while_locked")
      .set(validEmpSale)
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_before_lock")
      .delete()
  );

  // Admin unlocks confirmedLocked -> employee can modify today again
  await assertSucceeds(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      confirmedLocked: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_before_lock")
      .delete()
  );

  // Admin updates employee access to inactive -> employee can no longer create sales
  await assertSucceeds(
    adminDb.collection("pos_employee_access").doc(empEmail).update({
      isActive: false,
      updatedAt: new Date(Date.now() - 99),
    })
  );
  await assertFails(
    empDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pos_route_sales")
      .doc("emp_sale_after_revoke")
      .set(validEmpSale)
  );

  // Admin cleans up access record
  await assertSucceeds(adminDb.collection("pos_employee_access").doc(empEmail).delete());
});

test("PaymentNonWorkingDay rules enforce yyyy-MM-dd doc ID, schema, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const dateKey = "2026-12-31";
  const validPayload = {
    userId: ALICE_UID,
    dateKey,
    dateMillis: 1798718400000,
    note: "Fin de año",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  };

  const aliceCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_non_working_days");

  // Owner can create, read, list, update, and delete valid non-working days
  await assertSucceeds(aliceCol.doc(dateKey).set(validPayload));
  await assertSucceeds(aliceCol.doc(dateKey).get());
  await assertSucceeds(aliceCol.get());
  await assertSucceeds(
    aliceCol.doc(dateKey).update({
      note: "Descanso programado",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid dateKey format or mismatched dateKey rejected
  await assertFails(
    aliceCol.doc("not-a-date").set({
      ...validPayload,
      dateKey: "not-a-date",
    })
  );
  await assertFails(
    aliceCol.doc("2026-12-30").set({
      ...validPayload,
      dateKey: "2026-12-31",
    })
  );

  // Unauthenticated and cross-user access denied
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_non_working_days")
      .doc(dateKey)
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_non_working_days")
      .doc(dateKey)
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_non_working_days")
      .doc("2026-12-29")
      .set({
        ...validPayload,
        userId: BOB_UID,
        dateKey: "2026-12-29",
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_non_working_days")
      .doc(dateKey)
      .delete()
  );

  // Owner can delete
  await assertSucceeds(aliceCol.doc(dateKey).delete());
});

test("PaymentPlan walletFolderSlot accepts A1-A14 or empty string and rejects invalid slots", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const planRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payment_plans")
    .doc("plan_folder_test");

  // Create with valid slot A1
  await assertSucceeds(
    planRef.set({
      userId: ALICE_UID,
      name: "Préstamo Karla",
      displayLabel: "Préstamo Karla [ 1 / 4 ]",
      groupId: "grp_karla",
      startDateMillis: 1761480000000,
      dueDateMillis: 1762084800000,
      isRecurring: true,
      frequency: "WEEKLY",
      installmentNumber: 1,
      totalInstallments: 4,
      totalAmount: 1500.0,
      paidAmount: 1500.0,
      status: "COMPLETED",
      walletFolderSlot: "A1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update to A14 succeeds
  await assertSucceeds(
    planRef.update({
      walletFolderSlot: "A14",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Clear slot to empty string succeeds
  await assertSucceeds(
    planRef.update({
      walletFolderSlot: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Out-of-range or malformed slots rejected
  await assertFails(
    planRef.update({
      walletFolderSlot: "A0",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    planRef.update({
      walletFolderSlot: "A15",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    planRef.update({
      walletFolderSlot: "B1",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    planRef.update({
      walletFolderSlot: 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Cross-user update rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payment_plans")
      .doc("plan_folder_test")
      .update({
        walletFolderSlot: "A2",
        updatedAt: new Date(Date.now() - 200),
      })
  );
});







