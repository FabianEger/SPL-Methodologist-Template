# Reverse FCPRs: subtree outliers

Since the reverse subtree walk (2026-12-18, see `KARACEING.md`), the reverse Feature CPRs
(`consistency/.../karaceing/reverse/*ToFeatureModel.reactions`) offer only features in the subtree of P, the feature of
the containing element. The scripted decisions below chose a target feature outside subtree(P). The target can no
longer be chosen; it was not replaced by a different target. The dialog is answered with
`Feature of the containing element` (the element is mapped to P), and the affected assertions are marked with the
comment `subtree outlier`.

Count: 5 of the 15 scripted "To which existing feature" decisions (decisions of the BOM excluded).

| Test / scenario | Element | Containing element | P | Published target feature | Source of the published target |
|---|---|---|---|---|---|
| `ReportScenarioTest.reportScenario1VentedBrakeDisc` (R1) | requirement `ANF-R01` (PRJ) | section `DESRequirements` | `ProjectAndRequirements` | `HydraulicBrakes` (DES) | `REPORT_SCENARIOS.md`, R1 step 1 ("maps it to `HydraulicBrakes`"); scripted in `ReportScenarioTest` before 2026-12-18 |
| `ReportScenarioTest.reportScenario2TwoPieceCaliper` (R2) | requirement `ANF-R02` (PRJ) | section `DESRequirements` | `ProjectAndRequirements` | `HydraulicBrakes` (DES) | scripted in `ReportScenarioTest` before 2026-12-18 (`REPORT_SCENARIOS.md`, R2 step 1, names the caliper, not a feature) |
| `ReportScenarioTest.reportScenario6IntegratedAbsBots` (R6) | requirement `ANF-R06` (PRJ) | section `DESRequirements` | `ProjectAndRequirements` | `BOTSSwitch` (ELEC) | scripted in `ReportScenarioTest` before 2026-12-18; `REPORT_SCENARIOS.md`, R6 step 1, names `BrakeOverTravelSwitch` (DES), which `BOTSSwitch` replaced as the mapped feature on 2026-12-14 (`KARACEING.md`) |
| `ReportScenarioTest.reportScenario6IntegratedAbsBots` (R6) | device `IntegratedBrakeControlUnit` (ELEC) | circuit `BrakeSensors` | `Sensors` | `BOTSSwitch` (ELEC) | scripted in `ReportScenarioTest` before 2026-12-18; `REPORT_SCENARIOS.md`, R6 step 2, names `BrakeOverTravelSwitch` (DES), see above |
| `ReportScenarioTest.reportScenario9BotsSensor` (R9) | requirement `ANF-R09` (PRJ) | section `DESRequirements` | `ProjectAndRequirements` | `BOTSSwitch` (ELEC) | scripted in `ReportScenarioTest` before 2026-12-18; `REPORT_SCENARIOS.md`, R9 step 1, names `BrakeOverTravelSwitch` (DES), see above |

P is the first feature (in the order of `KARaceIngUtil.alive`) that corresponds to the containing element in the
initial state (`vsum/src/test/resources/initialstate`).
