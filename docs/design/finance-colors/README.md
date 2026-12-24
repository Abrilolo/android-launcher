# Finance concept color contract

This refinement retains the existing black surfaces, transparent outlined cards, typography, navigation and shared action controls. `before.png` records the installed baseline at 1080 × 2340. Only concept color assignment and explicit planned-status labels change.

| Concept | Color | Where |
| --- | --- | --- |
| Available / account balance | Sky blue | Today headline, breakdown |
| Spending | Peach | Today, period total, movements, registration |
| Income | Teal | Plan, movements, registration |
| Scheduled / fixed payment | Lavender | Upcoming cards, budget rows, breakdowns |
| Card / monthly payment due | Amber | Payable total, plan, breakdowns |
| Savings | Soft green | Savings goal and allocations |
| Spending caps | Periwinkle | Allocation total |
| Shared expenses | Mauve | Movements and expense breakdown |
| Withdrawal | Light cyan | Movements and registration |

Labels and signs remain visible: color is supplementary. Upcoming items keep concept identity; a separate text label and state dot show Scheduled, Due today, Done or Late. Negative balances and overspending remain alert pink-red. No calculations or stored data change.

Categories use stable names, not sorted list positions, in budget bars, pie charts and detail rows. Food, transport and other use peach, sky and lavender respectively. Custom categories use a deterministic palette (colors may repeat when many categories exist).

Verification uses the existing isolated DebugFinancePreview with in-memory example data. It never enables verifyPersistence or opens user repositories.
