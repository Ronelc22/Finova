const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_finova_1";
const BOB = "bob_finova_2";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const pastTs = () => new Date(Date.now() - 2000);

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).collection("accounts").get());
  await assertFails(db.collection("users").doc(ALICE).collection("transactions").doc("tx1").set({
    type: "EXPENSE",
    amount: 500,
    currency: "DOP",
    dateMillis: Date.now(),
    accountId: "acc1",
    category: "Food",
    description: "Lunch",
    recurring: false,
    tags: [],
    createdAt: pastTs(),
    updatedAt: pastTs(),
  }));
});

test("User profile create, partial update, immutability, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastTs();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set({
    userId: ALICE,
    displayName: "Ana Perez",
    primaryCurrency: "DOP",
    language: "es",
    themeMode: "DARK",
    biometricsEnabled: false,
    hideBalances: false,
    notificationsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).update({
    primaryCurrency: "USD",
    language: "en",
    visualStyle: "LIQUID_GLASS",
    accentColorHex: "#7C3AED",
    customAccentColors: ["#7C3AED", "#14B8A6"],
    glassIntensity: 0.8,
    surfaceTransparency: 0.65,
    blurRadiusDp: 16,
    cardCornerRadiusDp: 24,
    buttonStyle: "GRADIENT",
    chartStyle: "GRADIENT",
    visualDensity: "COMFORTABLE",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject invalid visualStyle
  await assertFails(aliceDb.collection("users").doc(ALICE).update({
    visualStyle: "NEON_INVALID",
    updatedAt: pastTs(),
  }));

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ displayName: "Hacked", updatedAt: pastTs() }));

  // Reject ghost field
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: pastTs() }));

  // Reject future timestamp
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ updatedAt: new Date(Date.now() + 60000) }));
});

test("Accounts, transactions, budgets, loans, goals, recurring, and subscriptions succeed for owner and block Bob", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastTs();
  const now = Date.now();

  // Account
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").set({
    name: "Banco Popular",
    type: "BANK",
    initialBalance: 85000,
    currentBalance: 85000,
    currency: "DOP",
    colorHex: "#10B981",
    iconName: "AccountBalance",
    archived: false,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Transaction (no @DocumentId id field)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_1").set({
    type: "EXPENSE",
    amount: 2500.5,
    currency: "DOP",
    dateMillis: now,
    accountId: "acc_1",
    category: "Alimentación",
    description: "Supermercado Nacional",
    notes: "Compra semanal",
    tags: ["hogar", "comida"],
    recurring: false,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Reject extra `id` field
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_bad").set({
    id: "tx_bad",
    type: "EXPENSE",
    amount: 100,
    currency: "DOP",
    dateMillis: now,
    accountId: "acc_1",
    category: "Otros",
    description: "Bad",
    recurring: false,
    tags: [],
    createdAt: ts,
    updatedAt: ts,
  }));

  // Reject negative transaction amount
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_neg").set({
    type: "INCOME",
    amount: -50,
    currency: "DOP",
    dateMillis: now,
    accountId: "acc_1",
    category: "Salario",
    description: "Bad",
    recurring: false,
    tags: [],
    createdAt: ts,
    updatedAt: ts,
  }));

  // Budget
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("budgets").doc("b_1").set({
    category: "Alimentación",
    monthlyLimit: 18000,
    monthKey: "2026-12",
    currency: "DOP",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Loan & LoanPayment
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("loans").doc("loan_1").set({
    name: "Préstamo Vehículo",
    lender: "Banreservas",
    initialPrincipal: 650000,
    remainingBalance: 480000,
    annualInterestRate: 13.5,
    monthlyPayment: 16500,
    startDateMillis: now - 86400000 * 300,
    dueDateMillis: now + 86400000 * 1000,
    paymentFrequency: "MONTHLY",
    totalInstallments: 60,
    paidInstallments: 10,
    amortizationMethod: "FRENCH",
    extraFees: 0,
    interestPaid: 65000,
    totalPaid: 235000,
    nextPaymentDateMillis: now + 86400000 * 15,
    accountId: "acc_1",
    currency: "DOP",
    status: "ACTIVE",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("loanPayments").doc("lp_1").set({
    loanId: "loan_1",
    accountId: "acc_1",
    amount: 16500,
    principalPortion: 11100,
    interestPortion: 5400,
    feesPortion: 0,
    extraordinary: false,
    dateMillis: now,
    transactionId: "tx_1",
    createdAt: ts,
  }));

  // Recurring & Subscriptions & Goals & Custom Category
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("recurringPayments").doc("rec_1").set({
    name: "Edeeste Electricidad",
    category: "Servicios",
    amount: 4200,
    currency: "DOP",
    dueDateMillis: now + 86400000 * 7,
    frequency: "MONTHLY",
    accountId: "acc_1",
    status: "PENDING",
    reminderDaysBefore: 3,
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("subscriptions").doc("sub_1").set({
    name: "Netflix",
    price: 9.99,
    currency: "USD",
    frequency: "MONTHLY",
    nextBillingDateMillis: now + 86400000 * 10,
    accountId: "acc_1",
    status: "ACTIVE",
    reminderEnabled: true,
    reminderDaysBefore: 2,
    totalSpent: 99.9,
    category: "Entretenimiento",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("goals").doc("g_1").set({
    name: "Fondo de emergencia",
    targetAmount: 300000,
    savedAmount: 120000,
    currency: "DOP",
    deadlineDateMillis: now + 86400000 * 365,
    monthlyContribution: 15000,
    accountId: "acc_1",
    iconName: "Shield",
    colorHex: "#10B981",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("customCategories").doc("cat_1").set({
    name: "Freelance",
    type: "INCOME",
    iconName: "Laptop",
    colorHex: "#3B82F6",
    createdAt: ts,
  }));

  // List queries succeed for owner, fail for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("accounts").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("loans").doc("loan_1").get());
});
