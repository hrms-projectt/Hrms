// S-25  Role-based view switching.
//   Finance Admin (and Super Admin) see everything: Gross, Deductions, Net Pay.
//   HR roles only see Gross Pay - Deductions and Net Pay are masked in the UI.
// NOTE: this only hides data on the screen. The real protection must also be on the backend.
export const FULL_PAY_ROLES = ["SUPER_ADMIN", "FINANCE_ADMIN"];

export const canSeeNet = (role) => FULL_PAY_ROLES.includes(role);

export const MASK = "••••••";
