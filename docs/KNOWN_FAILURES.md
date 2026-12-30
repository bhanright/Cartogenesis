# Known failures and test baselines

[TODO](TODO.md) | **KNOWN_FAILURES** | [RESEARCH](RESEARCH.md) | [CHANGE_HISTORY](CHANGE_HISTORY.md)

These notes preserve failures, control weaknesses and measurements from specific builds. Check the revision, seed and grid before treating an older result as current. When a test changes, record what changed and whether the assertion is active again.

## Sections

- [Recent changes and controls](#recent-changes-and-controls)
- [Continents and tectonic history](#continents-and-tectonic-history)
- [Climate and downstream changes](#climate-and-downstream-changes)
- [Earlier climate and circulation tests](#earlier-climate-and-circulation-tests)
- [Geometry and resolution](#geometry-and-resolution)
- [Test infrastructure and resources](#test-infrastructure-and-resources)

Each original note has an anchor based on its first line in `docs/TODO.md` at `a400f86f`. Search the Markdown source for `note-182`, for example, to locate the note that began on line 182.

## Recent changes and controls

<a id="note-br"></a>

- **Two narrow misses on the belts' new ground (BR, recorded, traced).** The replay of the young belts'
  window now cuts what rises from the sea and is rained on by its own ground, which moves every world,
  and two clauses of the everyday tier that stood just inside their bars now stand just outside. Neither
  bar is moved. *Seed 1234's shelf*: within a shelf's width of the coast 89.9% of the water stands no
  deeper than the break, against 90% (`ContinentalShelfTest`; 90.5% before, and seeds 7 and 42 hold 91.2
  and 94.3%). The deep cells of that band are 1,627 of 16,106, 1,529 of 16,029 before: 149 went and 247
  came, every one of the growth poleward of 60 degrees, and with the ice off the shelf is whole on every
  seed. They are the ice's fjords, as in the entry below, and whether a tenth is the right share for them
  to take is still not checked against Earth. *Seed 99's realm border*: one runs 37 steps straight down
  column 46 at (47, 19), against a bar of 36.5 (`GeometryGuardTest`, under `REALM_BORDERS_STRAIGHT`). A
  realm takes whole catchments, and on the smooth polar ice a catchment's side can run straight down a
  column: seed 99 has three such sides of 20 rows or more on the ice, where it had six, the longest 38 rows
  where it was 31, and this time the longest is a border between realms. What would settle it is a rule
  for dividing ice that has no drainage of its own. 2026-12-30, BR.

<a id="note-3"></a>

- **The ice after PF, larger on more snow (recorded, traced).** The rain now crosses the polar front,
  and at 512 rows the land poleward of 60 degrees rains 282, 208 and 274 mm a year on seeds 7, 42
  and 1234 against 216, 176 and 229 before. The sheets stand on 5.0, 5.5 and 7.9% of the land
  (4.4, 4.8 and 6.9) and 1,382, 960 and 1,708 m thick on average (1,098, 804 and 1,502). Four clauses
  moved with them: the fjords take 13 and 14% of the shelf off seed 7's and 1234's north- and
  south-facing coasts, over the clause's tenth (`ContinentalShelfTest`; with the ice off the shelf is
  whole, on both trees); seed 7 keeps 0.53 of its water past the notch, 0.49 before, against a half
  (`OutletIncisionTest`); the ice's parallel bars add 4.07% to seed 718106's standing water and 2.55%
  to seed 7's, 1.22 and 2.11% before, against 2% (`GlaciationCombTest`; 718106's lakes at 1,024 rows
  cover 4,438 cells against 2,026); and the lakes at 99's northern ice margin now
  measure as running along the rows (the geometry guard). Whether a tenth is the right share of a
  glaciated shelf for fjords to take is not checked against Earth. Lakes cover more cells on
  all three (1,891, 757 and 2,904 against 1,467, 614 and 2,624), which the entry on lakes covering
  twice Earth's share already holds against the model.
  The longest straight ice edge, seed 42's 168 cells at 1,024 rows (`IceSheetTest`), is 25 km of coast
  0.4 degrees from the south pole, 163 cells before. 2026-12-26, PF.

<a id="note-100"></a>

- **The drawing's figures on phase 5's ground (P5J, recorded).** Mars's river and lake stand 4.9 off
  the darkest tenth of its land against 5.0 (`WaterColorTest`); two cells of the satellite's world draw
  less green under more cover (`SatelliteStyleTest`), a clause recorded three times before and never
  traced; and the temperate rainforest's canopy spreads by 0.017 at a mean of 0.949, against a floor of
  0.02 written for biomes with room above their mean (`VegetationTintTest`): the clause already excuses
  a biome too bare to vary and not one too full. 2026-12-25.

<a id="note-123"></a>

- **Ruled bars of standing water in the ice's latitudes (P5J, rule 13, not traced).** Three lakes on seed
  1234 at 512 rows and one on the reported world at 1,024 run 24 to 37 cells straight within a cell of a
  line, at 68 degrees and beyond (`StraightRunTest`); W2d and W2e recorded one each there. Whether they
  stand along the ice's margin is not read. Seed 42 at 1,024 rows holds one ice-made lake that is a
  straight one-cell line, as six chunks before it have (`GlaciationCombTest`). 2026-12-25.

<a id="note-128"></a>

- **Whether four layers' preference for the rows' bearing lies at the poles (P5J, not traced).** Lake
  fans and isobaths on seed 99 and the satellite's rock on seed 7 at 512 rows project 1.54 to 1.64
  times as far along the rows as their neighbors' bearings, recorded beside the polar lines
  (`GeometryFindings.LINES_AT_THE_POLES`). The bearing count read within 60 degrees of the equator
  would settle it. 2026-12-25.

<a id="note-133"></a>

- **The 250 mm isohyet's straight edge (P5D-5, not traced).** Seed 969495's went from 400 km to 747
  with phase 5's wave wind (`RainGeometryTest`). 2026-12-25.

<a id="note-199"></a>

- **The unresolved relief breaks the erosion's ordering (TH1-2b, grown at TH1-2c; recorded as a known
  failure, TH1-1c fixes it first).** Two clauses read one defect. `ImplicitIncisionTest` (the bounds
  clause) finds, from round 0 on seed 42 at 256 rows, 19 cells of one row (cells 526 and 530 to 547)
  graded to 10,160 to 10,168 m over a base of 10,082.7 m, 77 to 85 m above it (the list stops at its cap of
  20 entries); `ReceiverClampTest` finds 2,085, 2,143 and 1,956 channel cells below the cell they drain
  into over the twelve rounds on seeds 718106, 42 and 7 at 256 rows, against none before. Both began at
  TH1-2b's commit 88f81118, which holds the relief finer than a cell above its channel, and TH1-2c's
  square-root law grew them. The next chunk changes every world and is re-recorded anyway, so it should
  fix the ordering first: the cell's graded level and the channel's must be read from the same surface.
  2026-10-26, TH1-2c.

<a id="note-209"></a>

- **The cover clause's realised share sits 8% past its tolerance at a meter's rate (TH1-2c, recorded;
  float noise, not a bias).** `ClimateFedErosionTest`, "cover on the ground holds the incision back":
  on seed 7 one cell at a law's rate of 1.07 m (the floor is 1 m) reads the realised share 1.08e-3 off
  `e(1+F)/(1+eF)` against a tolerance of 1e-3, and the clause passed at 51e6b105. Read first: over seed
  7's 7,023 cells under F 0.1 the signed departures average under 3e-5 in every band of the rate (2.7e-5
  under 2 m, -2e-6 to 5 m, 1e-7 beyond), and the worst in a band falls as the rate rises, 1.1e-3 under 2 m,
  4.7e-4 to 5 m, 1.9e-4 to 20 m, 5.6e-5 beyond: a millimeter of float height field over the cell's cut,
  which is what the tolerance's own comment names. The tolerance is not widened. What would settle it is
  a floor on the rate that leaves the quotient its three decimals (a few meters, not one), or the
  shares read in a wider type; whoever re-records the tier decides which. 2026-10-26, TH1-2c.

<a id="note-219"></a>

- **TH1-2c grew the Earth-likeness suite's failure set (recorded under `LAW_SETS_EVERY_CUT`; the
  humid-channel regression is TH1-1c's to check).** On the final worlds seed 42's humid country
  carries 1.52 times the channel per unit of land that its semi-arid country does (Moglen, Eltahir and
  Bras have it below one; the pooled four read 1.10), seed 99's drainage density peaks in HUMID and
  not in a dryland, and the pooled coast reads a box-counting dimension of 0.798 (it was 0.787 when
  recorded; Earth's 1.25). The humid country's channel is the one to check first, together with the
  ordering finding above: whether the relief held above a channel since TH1-2b is what lifts the
  humid country's density is not yet measured. 2026-10-26, TH1-2c.

<a id="note-227"></a>

- **A lake fan is laid as a strand one cell thick, doubling back at its end (TH1-2c, recorded under
  the geometry guard as `LAKE_FAN_STRANDS`; the next erosion chunk).** `GeometryGuardTest`, seed 99 at
  512 rows, "lake fans" under the creases detector: 7.04 against a bar of 6.15, a 173 degree turn at
  (884, 446). A dump of the deposition mechanism round it shows seven cells of fan in row 446
  (columns 884 to 890) with none in the rows above or below, and a second strand of ten cells in row 447
  (891 to 900) stepping one row down from its east end: two runs along a row meeting at a one-row step,
  which is what the detector reads as a crease. Why the fan lies in strands is not traced. Rule 13.
  2026-10-26, TH1-2c.

<a id="note-235"></a>

- **The sheet mask's edge runs along a row again (TH1-2c, recorded under the geometry guard's
  `ICE_EDGE_ALONG_A_ROW` name; TH1-1c or the next ice chunk).** `IceSheetTest`, "the sheet mask's
  edge follows the ground": the largest sheet's longest straight run lies along bearing 0, 38 cells on
  seed 718106 against 36.2 allowed and 45 on seed 7 against 42.4. It is the crease the geometry census
  records on the sheet's ground (seed 7: 44 cells at (917, 9) near the north pole), read by the mask's
  own instrument; the two were not matched cell for cell. Rule 13. 2026-10-26, TH1-2c.

<a id="note-392"></a>

- **The history's crust area balance sits near its bar (TH1-2, measured).** With the upper plates
  shortened at their trenches the crust's area moves by -12.6% and -12.9% on seeds 7 and 1066 over
  200 Myr (bar 13.9%; without the shortening and the widening, -3.8% and -4.2%), the margins'
  shortening booking -5.5% and -6.2% of the start. The coupling is Heuret and Lallemand's
  (`Vd = a Vup`, Earth's continental upper plates advancing at up to 48 mm a year in their table),
  but by a rough count against their table the history's continents meet about twice Earth's length
  of trench, and the books' sources hardly make area: island arcs became continent over 0.00 to
  0.05% of the start. The slab-controlled segments' own back-arc spreading, Heuret and Lallemand's
  other 40% of the deforming ones, is not modeled, and would make area where it opens.
  2026-10-24, TH1-2. **TH1-2b:** with the advancing plates shortened only as often as Heuret and
  Lallemand's Table 1 finds at their speed (none of 18 segments under 30 mm a year, 17 of 24 over
  40) and by their measured anchorings (median 0.12), seeds 7 and 1066 move -13.1% and -13.2% (bar
  13.9%); drawn at that share with the old anchorings they moved -17.8% and -17.3%.

<a id="note-439"></a>

- **The crust's divider dimension moves with the lattice's turn at the bar's edge (TH1-2b,
  recorded; TH1-2c, closed).** On the standard four, 1.170 as drawn and 1.151 turned, 0.0192 apart
  against a bar of 0.0190 (`CrustMapGeometryTest`); over ten seeds the paired difference is 0.010 at
  1.4 of its standard errors, the straight runs' 0.025 at 2.1. The straight-run clause TH1-2 recorded
  is held again. 2026-10-25, TH1-2b. **TH1-2c:** real, and from the lattice's axis (the first entry);
  with each world's lattice turned by its seed the dimension reads 0.004 apart (bar 0.012), corners
  0.011 (0.029), straight runs 0.015 (0.045), all held. The polygon clause now reads turns on the
  ground, the spiral lattice's corners spread over 50 to 70 degrees once it no longer lies along the
  map's rows, and the seam clause reads the lattice as drawn, a coast crossing a turned lattice's
  polar cap being no seam.

<a id="note-449"></a>

- **What TH1-2 moved in the everyday tier (recorded).** On the history's new worlds, each a known
  failure against its finding: the land holds too little above 2 km, 2.9% against Earth's 11.3%
  (`HypsometryTest`, where TH1-1 recorded the opposite miss), and the isolated wet spots the high
  ground raises fall to 0.18 of Earth's (`RainPlacementEarthTest`), both the scarce high ranges of
  the entry above; the sea-level cut on seed 7 lands 1,204 m under the declared shoreline at 256 rows
  (`UnitsTest`), that seed's crust having lost an eighth of its area (the area entry above); seed
  1234's July boundary layer follows the drag balance at r = 0.305 against a bar of 0.50
  (`BoundaryLayerTest`); the site world 718106 carries a sheet again, 1,642 m thick over 509 km,
  under Greenland's divide (`IceSheetTest`; 1,948 m over 548 km on TH1-2c's worlds); seed 42's cold
  coasts settle 1.5% better than its warm (`OceanCurrentTest`); one realm's piece is stranded in
  another at 256 rows (`RealmSpreadTest`);
  and the crust edge's straight runs read 0.341 as the lattice lies and 0.273 turned, 0.068 apart
  against a bar of 0.067 (`CrustMapGeometryTest`, rule 13's turned lattice). Over ten seeds the
  turned and unturned lattices read 0.316 and 0.289, the paired difference 0.027 at 1.7 of its
  standard errors: not settled either way, and worth a look, since the upper plates' shortening
  makes active margins follow plate boundaries, which are paths on the lattice. Armed, their worlds
  passing: the coldest eastern-boundary water's latitude, the habitable land settled, the pooled
  tropical desert band, seed 42's steep ground's isotropy, the one-cell river course and the
  planet's mean temperature. In `:cartography`: the satellite world 969495 has too little ground at
  the tree line for the alpine clause (69 cells against 500, the scarce high ranges again), and seed
  42's coast prefers the row's bearing where its land meets the south pole (named with the
  history's lines at the poles); the rift sills are read on seed 14, since seed 42 keeps no
  north-south rift; armed there, the steppe's band, the sky's contrast, the slope floor and Mars's
  water. In `:desktop`: two pixels of river ink on water with no land beside them on seed 298405
  (`RiverWidthTest`, as TH1-1 recorded on 1234). 2026-10-24, TH1-2.

<a id="note-474"></a>

- **What TH1-2 moved in the deep tier (recorded).** On the history's new worlds, each a known
  failure against its finding: the lake fans put 1.26% of their perimeter in straight grid-axis
  runs against the 1.05% bar (`DeltaOutlineTest`); one ice-made lake is a straight one-cell line on
  seeds 718106 and 7 at 1,024 rows, a rule 13 finding not traced (`GlaciationCombTest`); 0.799 of
  the drowned continental crust lies within 800 km of the edge against 0.80 (`GroundTextureTest`);
  the subtropical highs stand 10.12 hPa over the mean pooled against Earth's 11.0 to 12.7
  (`MeanCirculationEarthTest`); the deserts end along a row at 408 km pooled and the 250 mm
  isohyet at 590 km against main's 311 and 487 (`RainGeometryTest`). `BoundaryPairTest`'s clause
  that an Andean margin and a collision plateau are different shapes, recorded since TH1-1, now
  reads its pooled ratio as not a number: the belts are no longer stamped on the boundaries, so
  the profile it measures from the boundary has no Andean belt to find; it wants restating on the
  history's belts (a thrust belt 450 to 750 km behind its trench against a plateau). The stamped
  collisional and Andean uplift rates (`TectonicsConfig.collisionUpliftMmPerYear`,
  `andeanUpliftMmPerYear`) no longer reach the world, those belts' rock rising at the crust's
  thickening rate: `IncrementalReuseTest` moves the island arcs' rate instead, and
  `IsostasyTest`'s collision-rate derivation reads a setting nothing uses; both settings want
  retiring with that derivation. Armed, their worlds passing: the dissection pin's flat-rain
  control, the old delta slab, the square-fan control, the comb of ice bars, the uniform-crust
  control's drowning, the ice cap's bed and moat, seed 42's foreland moat, the subtropical ridge's
  summer move, the cold dry interior's ice, the sheet's edge round the pole, the sheet's flow down
  its own surface, seed 1's dry basin, and both of the Caspian clauses (the cap's bed, seed 42's
  foreland moat and the ridge's summer move failed again at TH1-2c and run as known failures in
  `IsostasyTest` and `MeanCirculationEarthTest`). Four classes ran out of
  heap together and passed alone (`GlaciationLatticeTest`, `IceSheetTest`, `LakeWaterBalanceTest`,
  `RealmIdRangeTest`), as at TH1-1b. In `:cartography`'s deep tier the relief's exaggeration
  sweep finds no clear exaggeration at all on the gallery ground, its first step already pinning a
  face of the cone (NaN, which the clause as written let pass and so read as fixed), the ground the
  replay dissects being steeper in its tail; `EarthSizeGeometryReport` ran out of heap with the rest
  and passed alone. In `:desktop`'s, seed 42's widest river stroke at 1,024 rows stands at 4.864 px
  against the full pen's 4.915, and four sea cells come back above the stated sea level, as at C1b
  (six on TH1-2c's worlds). 2026-10-25, TH1-2.

<a id="note-505"></a>

- **`:ui`'s tier fails as it did on TH1-1b (measured at TH1-2).** Eleven of its 160 tests fail on
  both trees alike: `BugReportTest` expects the ocean coverage at 62% where the default has been 71%
  since TH1-1, and nine cases that generate worlds run out of the test task's heap in
  `OceanStage.cancellableRound` (`CartoucheTest`, `GenerationProgressTest`, `SavesAndExportsTest`,
  `SettingsTest`, `WorldLinkWorldTest`). Not TH1-2's; a heap for the task or smaller worlds would
  settle the second. 2026-10-24, TH1-2.

## Continents and tectonic history

<a id="note-557"></a>

- **The history's lines near a pole run along the map's rows (TH1-1, recorded).** The crust's
  edge, the plate boundaries and the coast and contours drawn on them run 36 to 307 steps along a
  row within a few degrees of a pole on the standard worlds, and the plate boundaries' bearing
  count reads 1.5 to 1.8 east-west over the whole map: on the ground they project 0.98 to 1.08 as
  far east-west as north-south, on the map 1.57 to 1.68, the equirectangular grid's own stretch
  (`GeometryFindings.HISTORY_LINES_AT_THE_POLES`). The census reads the map, and the history is
  drawn on the sphere. Whether the census should read a line's run on the ground near the poles, or
  the map should draw them otherwise, is a question for the drawing. 2026-10-20, TH1-1.

<a id="note-565"></a>

- **The history's worlds move the climate's guards (TH1-1, recorded).** With continents inside
  plates and the sea at 71% of the planet the land carries desert at x0.36 Earth's share
  (`WaterColumnEarthTest`; it was x0.85 at W2h on main's worlds at 62% sea) and imports 50,397 km3
  of water a year at Earth's land area, 97 past the top of Rodell's range (`RainPlacementEarthTest`);
  one boundary-layer reading falls outside and the drag balance's correlation drops to 0.35
  (`BoundaryLayerTest`); seed 7's coldest eastern-boundary water lies at 48 degrees
  (`ColdWaterPlacementTest`), its sheet stands 4,803 m, 27 m past Earth's deepest sounding
  (`IceSheetTest`), and seed 99's planet stands at 13.04 C (`SeaSurfaceEarthTest`); on the 12,000
  km calibration planet two seeds' flanks are combed down the columns past the factor
  (`CombGuardTest`; on TH1-2c's worlds seed 42's alone, and both seeds' comb on both axes three to
  eight times the router's own, against seven to ten when it was named). Each runs as a known
  failure under TH1-1; which part is the sea level and which
  the history is not separated. Clauses recorded on main pass on the new worlds and are armed, some
  of them (the lakes' pieces and basins, the peoples' unsettled land, the land's rain against its
  potential) after failing on the history's first worlds: they sit at their margins and come and go
  with the ground. 2026-10-21, TH1-1.

<a id="note-581"></a>

- **What the history moved in the deep tier (TH1-1, recorded).** On the interim belts, which TH1-2
  redraws: seeds 5, 22 and 23 draw no collision plateau broader than their margin and pooled the
  plateau is 1.02 times as broad for its height, the one-profile control reading no margin at all
  (`BoundaryPairTest`), seed 17's rift axis stands +0.033 above its flanks, and one seed in four
  offers a range to `ClimateFedErosionTest`. Of the ground: seed 1234's sea mode stands at -5,325 m
  where its floor is oldest (`IsostasyTest`, as `EarthLikenessTest`), seed 42's foreland moat lies at
  the window's last bin with nothing beyond to rise, seed 7's ice moat is 226 m of the 1,408 its ice
  floats out at, the ice takes cold country's lakes only from 0.45 to 1.04 per 10,000 cells
  (`GlaciationTest`), seed 1's dry sample is 295 cells and stays at 84% of its spill
  (`LakeWaterBalanceTest`), no seed starts with a lake over the Caspian's share
  (`OutletIncisionTest`), the incision leaves one channel cell below its receiver on seed 42
  (`ReceiverClampTest`) and two seeds carry a marginal snow band (`SnowBalanceTest`). Of the air:
  seed 7's equatorial basins stand 0.19 hPa lower in the east (`AirSeaEarthTest`), the rain's largest
  step across a row pools at 4.36 against main's 3.72 (`RainGeometryTest`), and two controls no
  longer fail: the belts alone reverse the subtropical coasts, +0.19 against -0.20 m/s
  (`PressureWindTest`), and hotspot cones eight times as wide raise 4.40% of a larger ocean's floor
  (`BoundaryPairTest`). The synthetic belt of `IsostasyTest`'s steady state fails on main as here:
  on its 200 km world no heating latitude closes the Hadley cells. In the whole deep tier at once
  five classes ran out of their 5 GB workers and pass alone. 2026-10-21, TH1-1.

<a id="note-623"></a>

- **The drawing's calibrated figures moved with the ground (TH1-1, recorded).** The relief's slope
  floor reads 0.14 against `EngravingPlan.SLOPE_FLOOR`'s 0.06, its haze matches at 0.12 against 0.10,
  the sky draws 13% flatter than the lamp and the steepest exaggeration that pins no face of the
  gallery's cone is 48 against the declared 37.5 (`ReliefShadingTest`), the pen's ink runs 33.7 degrees
  from the aspect and its gain puts the widest stroke at 0.99 of the land (`PenAndInkTest`), Mars's
  water reads 4.7 against its land (`WaterColorTest`), 16 cells of seed 969495 draw less green under
  more cover (`SatelliteStyleTest`), and on seed 1234 two pixels of river ink cross a passage at
  least three cells wide, which the stroke count exempts and the pixel count does not
  (`RiverWidthTest`). Each was set on main's worlds; whether to re-derive them is the drawing's
  question once the belts (TH1-2) and margins (TH1-3) settle the ground. 2026-10-21, TH1-1.

<a id="note-633"></a>

- **What TH1-1b moved in the deep tier (recorded).** Lost their controls: the circulation's control
  ocean is solved by its cycles alone in 14 (13 since) and no longer stalls, so the rescue is not
  exercised
  (`CirculationRescueTest`); the old slab lobe lies flat on three seeds of four
  (`DeltaMouthTest`); the seam's control draws no seam past 235 km (`LocalCirculationEarthTest`); the
  uniform-crust control drowns 0.823 of its crust at the rim (`GroundTextureTest`); no standard world
  has a cold dry interior to measure (`SnowBalanceTest`). Moved: seed 42's flat-rain control ranks
  against the rain (-0.048, `ClimateFedErosionTest`); seed 42's sheet round the south pole runs 47
  cells along a row against 45.6 allowed and flows outward at 67.9 degrees off radial against 67.5
  (`IceSheetTest`); the bed under seed 7's cap sinks a hair past Airy's own share and its moat is 173
  m of the 1,096 its ice floats out at (`IsostasyTest`); seed 42's southern ridge moves 10.0 degrees
  (`MeanCirculationEarthTest`); the continents recycle 0.275 of their rain (`MoistureBudgetTest`);
  seed 1234 starts with a lake 2.13 times the Caspian's share that keeps two thirds of its world's
  water (`OutletIncisionTest`); its lowstand drowns no valleys, 224 mouths inside an inlet against
  232, the three seeds pooling 1.12 times against 1.5 (`SeaLevelHistoryTest`). Armed, their worlds
  passing: the equatorial basins' eastern pressure (`AirSeaEarthTest`), the rift's axis
  (`BoundaryPairTest`), the ranges on offer to the climate-fed erosion (`ClimateFedErosionTest`), the
  continents shelved rather than flooded (`GroundTextureTest`), the sea's mode on seed 1234
  (`IsostasyTest`), seed 1's dry basin (`LakeWaterBalanceTest`), the subtropical coasts and the
  interior's rain under the pressure term (`PressureWindTest`), the rain's step across a row
  (`RainGeometryTest`) and the channel below its receiver (`ReceiverClampTest`). `DepositionTest`
  read 140 cells of the logged erosion off the generated world in the whole tier at once and none
  run alone. 2026-10-22, TH1-1b.

<a id="note-661"></a>

- **The largest plate of a world never broken stands above Earth's largest (TH1-1b, P5A).** The 26
  plates TH1-1b recorded on seed 718106 came from the history splitting the next largest plate
  whenever the oversized one held, which P5A fixed. The history now ends with 15 plates, the largest
  0.243 of the sphere against the Pacific's 0.205. 2026-12-25.

<a id="note-665"></a>

- **On the history's dispersed worlds the land's water cycle stands off Earth's (TH1-1b, recorded).**
  With the continents parting at Earth's speeds the standard worlds' land is smaller pieces spread
  over both hemispheres, and the land's rain reads 981 mm a year, x1.30 Earth's
  (`RainAgainstEarthTest`); the rain that last evaporated from land x0.69 Earth's, the rain falling
  where the potential is under half of it x1.54, the humid continental and polar groups giving back
  x0.79 and x0.78 of Earth's share and the polar evaporating x1.51 its millimeters
  (`GroundReturnEarthTest`); the land's desert x0.44 Earth's share (it was x0.36 at TH1-1). Each runs
  as a known failure under TH1-1b; which part is the new layout and which the sea's share taken by
  area is not separated. 2026-10-21, TH1-1b. **At PF** the humid continental group's millimeters are
  inside the bar and the arid group's outside it, x1.29 Earth's where 538ccb9a read x1.23: arid land
  rains more and returns the same share of it. 2026-12-26.

<a id="note-676"></a>

- **Other clauses the TH1-1b worlds moved (recorded).** Seed 42's steep ground falls 19.2 m a km down
  a column against 15.8 along a row, 1.22 apart against `GroundIsotropyTest`'s 1.2, its land now
  reaching the south pole under ice, the cause not traced; seed 7 leaves 11% of its habitable land
  unsettled against a bar of 10% (`CultureRealmTest`); seed 99 carries one course of a single cell of
  land into water (`RiverCourseTest`); seed 42's shelf, drawn off the plain jump flood, stands three
  cells a whisker off the true distance (A-I11, `JumpFloodDistanceTest`); and seed 718106 at the
  defaults, its supercontinent never broken and clear of both poles, carries no ice, so the
  ice-sheet clauses read the other three of their four seeds (`IceSheetTest`). Armed, their worlds
  passing: the boundary layer's two clauses (`BoundaryLayerTest`), the isolated wet spots
  (`RainPlacementEarthTest`), the half-grabens' lengths (`RiftIdentityTest`) and the ice sheets'
  thickness (`IceSheetTest`, the thickest 4,655 m). 2026-10-21, TH1-1b.

<a id="note-705"></a>

- **Sea-floor age is young on some worlds (TH1-1, measured).** The floor's mean age on the map
  reads 30 to 60 Myr on the standard seeds at 512 rows against Earth's about 60 (the history's own
  ridges spread at a mean half rate of 23 to 52 km a Myr); its area falls with age as Earth's does.
  Seed 99's floor, 34.5 Myr on average and 0.048 of it older than 100, stands 5 to 6 km deep over
  0.077 of it, under `ContinentsInsidePlatesTest`'s 0.11 (recorded); seed 42's, 30.3 Myr, over
  0.120. 2026-10-20, TH1-1.

<a id="note-1805"></a>

- **Two misses H1's ground exposed, recorded rather than fixed (H1).** `GeographyAuditTest`'s
  pooled tropical band: desert covers 0.71 of the world's own share between 0 and 15 degrees
  against Earth's 0.27 and its bar of twice that, seed 42 reading 1.25; the horse latitudes' clause
  holds. The climate is not this chunk's, and the cause is not isolated. And `LakeBodyTest`: seed
  42 at 512 rows holds a three-cell lake (lake 15) whose surface stands at the ground of the one
  cell between its two hollows, to the sixth place, and the river stage leaves that cell dry, so
  the lake is two pieces at one level; the pocket rule's tie at the saddle is the river stage's
  (`LakePockets`). 2026-10-10, H1.

<a id="note-1819"></a>

- **The Earth-sized planet's physical known failures (K2).** Recorded, each with its figure, where
  a guard set on the 12,000 km planet's worlds reads the Earth-sized planet's and misses Earth's
  figure (C1b's worlds pass and arm six: the cold coast, the dome flow, the clamp, the
  doubled slant, the dry basin's endorheic lake and the Caspian clause's over-large starts): `CurrentFeedsRainTest` (seed 7's sample cold coast is shorter than the sample asks, and
  its warm sample coast comes out half a percent drier with the coupling on, 3.3% at C1b),
  `GlacialBasinShapeTest` (the ice leaves ground level to a meter over more than Salar de Uyuni's
  10,582 km²), `GlaciationCombTest` (one ice-made lake a straight one-cell line along a D8
  bearing, rule 13), `GroundTextureTest` (the drowned continental crust lies 0.47 within 800 km of
  its edge against Earth's 0.80: the continents are flooded rather than shelved), `IceSheetTest`
  (seed 7's sheet flows outward a hair short of what its dome owes), `IsostasyTest` (the moat round
  the ice is under a fifth of Airy's share), `MeridionalWindTest` (seed 9's monsoon coast 0.10% of
  land), `MoistureBudgetTest` (the continental recycling ratio about 0.5 against Earth's 0.30 to
  0.45), `ReceiverClampTest` (the clamped incision leaves a channel cell below its receiver, which
  the FastScape bound says it cannot: a numerical defect to trace; passing at C1b and armed, the
  cause untraced), `SeaLevelHistoryTest` (seed
  42's lowstand drowns no valley, and pooled the lowstand leaves 1.06 times the estuary mouths
  where a drowned valley owes 1.5) and `LakeWaterBalanceTest` (the dry basin's lake spills into a
  lower hollow that keeps no water, a playa downstream of a lake). And three instruments: `OutletIncisionTest`'s Caspian clause sees no seed start with a lake over the
  Caspian's share, since K2's Budyko runoff, so it cannot show the notch taking one down and wants
  seeds that do; `GridShapeTest`'s doubled-slant control moves no band of the Earth-sized
  planet's rain past the spread measured on the 12,000 km planet's worlds, which wants
  re-measuring there; and
  `RibbonLandTest`'s strip is a share of the map's width (`w / 170`, 71 km of half-width on the
  12,000 km planet and 236 km on Earth's), so the case runs on the calibration planet until the
  strip is a width on the ground and the Earth-sized world is held to Earth's 0.7 to 1.0% of land.
  2026-10-08, K2. **H1's ground clears nine of these, and they are armed:** `CurrentFeedsRainTest`'s
  cold and warm sample coasts, `GlaciationCombTest`'s straight lake, `IsostasyTest`'s moat (62 m of 239, on
  a thinner sheet rather than a deeper moat) and its foreland, `ReceiverClampTest` (no cell is
  left below its receiver now, but the cell K2 found was never traced, so the defect may stand
  elsewhere), `SeaLevelHistoryTest`'s seed 42 and its pooled estuaries (1.55x), and `LakeWaterBalanceTest`'s dry basin on the
  re-picked sample. The drowned crust is worse (0.394 at 512 rows) and is H1's entry above; the
  rest stand. 2026-10-10, H1.

<a id="note-2457"></a>

- **Fix 2 redrew every continent, and twenty clauses its new worlds tipped run as known failures,
  each named for where it is next taken up.** The plate partition moved from a chamfer on square
  cells to Euclid on the ground, so every seed's continents are new, and a clause that reads one
  sample of them moved with them. Each runs under `KnownFailures` with the figure that tipped it:
  - *the plates*: seed 42's old belts stand within 52 cell widths of a present boundary
    (`TectonicHistoryTest`); seed 42's foreland falls to the edge of the collision's own
    ground with no rise beyond (`IsostasyTest`); and the author's world at 2048 holds 2 rift lakes,
    the deepest 454 m, under Malawi's 706, where it held 4 and the deepest 1,025 m
    (`RiftDepthAuditTest`, the audit tier);
  - *the ice* (chunk 5): the bed under seed 7's cap sinks a metre past Airy's share of its column
    (`IsostasyTest`); sheets as wide as Greenland's grow on high plateaus and stand under its 2,000 m
    (`IceSheetTest`, seeds 718106 and 7; armed at C1b, whose snow thickens them past it); seed 59758's sheet edge runs 70 cells along a row, the
    census's ice-edge finding (`IceSheetTest`);
  - *the erosion* (chunk 3, done as Fix 3 and Fix 3b): the coast's projection ratio and the valley
    notch, both under B-D1 (`GroundIsotropyTest`, `ValleyIncisionTest`); seed 1234's windward flank
    cut 1.26 times as hard for 3.5 times the rain, under the law's 1.49, 1.12 since Fix 3
    (`ClimateFedErosionTest`). The notch and the flank are armed at Fix 3b; the coast's ratio is
    recorded under its own finding;
  - *the water*: the notch's three largest-basin clauses (`OutletIncisionTest`), armed again at Fix 3
    once the notch began at the basin's lip; the flat potential
    at 4.7% of a generation on seed 7, past rule 8's hundredth, because the redrawn world's flats
    hold twice the cells (`FlatCourseTest`) — a device path, or a cheaper solve, is owed;
  - *the climate*: the pooled recycling ratio, 0.292 against Earth's 0.30 (`MoistureBudgetTest`,
    both clauses); seed 1's cold-current coast, 0.66% wetter with the coupling on
    (`CurrentFeedsRainTest`); the tropics' pooled desert share, x0.69 against a bar of x0.54
    (`GeographyAuditTest`); the warm-current west coasts at 50-60 degrees forested on one seed of
    three, 64.0%, 12.7% and 34.3% where they were 56.9%, 41.1% and 62.1% (`ColdCapReportTest`, the
    audit tier);
  - *the coast*: seed 298405's coast, 1.092 by ruler on the ground (`LittoralCoastTest`);
  - *the distance*: seed 42's shelf, drawn off the plain jump flood, off Euclid by 0.0016 of a cell
    width on nine cells, under A-I11 (`JumpFloodDistanceTest`).
  Measured, and not tuned: no bar moved to take any of them in. 2026-09-24, Fix 2.

## Climate and downstream changes

<a id="note-736"></a>

- **The tropics' deserts grow (W2h, recorded).** Under the extrapolated stationary waves and the
  cells' edges by sector the standard worlds at 512 rows carry 16.1% desert pooled (x0.85 of Peel's
  19.1%, armed in `WaterColumnEarthTest`), but within 15 degrees 18.1%, x3.49 of Earth's 5.2% (x2.12
  at W2f); at 1,024 rows seed 42's tropical land is 21.8% desert against 13.9 at W2g, 969495's 10.0
  against 7.5 and 7's 11.5 against 8.2. Most of the growth follows the waves' winds: on the same
  ground the extrapolation alone takes seed 42's tropics from 13.6 to 18.2%, and with the edges by sector
  the world stands at 21.8 on its own ground. The free troposphere's eddy winds dry the continents' interiors (the entry "The
  stationary waves' eddy winds still dry the land"), and the extrapolation strengthens the 850 hPa
  wind under latent heating by a tenth. Sixteen levels give seed 42's tropics 11.8%: the
  extrapolation's tropical drying is its own, not the converged answer's (the first entry above).
  2026-10-18, W2h.

<a id="note-753"></a>

- **The drawing's figures on W2h's ground (recorded).** Scroll's steppe stands 23% of the way from
  its desert to its forest on the gallery's world, under the 25% bar (`ClimateTintTest`), and seed
  7's drawn coast has 940 of its 1,891 vertices where the ground and the mask agree, a hair under
  half (`CoastLineTest`); both moved with the climate, as at A1-6b, W2b and W2d. 2026-10-18, W2h.

<a id="note-810"></a>

- **What W2h's climate moved in the deep tier (recorded).** Each a consequence of the new rain, not
  traced further: the sample's cold-current coast 3% wetter with the currents on, 319 against 309 mm
  (`CurrentFeedsRainTest`); the square-fan control's straight-run share 1.00%, a hair under its
  1.05% bar (`DeltaOutlineTest`); the wet basin sample 842 of its 1,358 cells at the balance
  (`LakeWaterBalanceTest`); seed 42's southern ridge moving 10.4 degrees between its seasons, a row
  past ten (`MeanCirculationEarthTest`); the pressure term no longer widening the interiors' rain,
  1.414 against 1.428 (`PressureWindTest`); the pooled largest lake 1.21 times the Caspian's share,
  seed 59758's at 1,024 rows 5.24 (`OutletResolutionTest`). Armed: the deserts' edges along a row,
  the iced zone's lakes, the dry basin's lake, the incision's clamp and the snow's marginal band.
  2026-10-18, W2h.

<a id="note-1046"></a>

- **The desert's edge along the belts' factor (W2f, rule 13, recorded).** Seed 7's desert ends along
  a row for 644 km at 19.95 S (rows 625 and 626 of 1,024; 497 km on W2e's ground), where the
  year's rain steps along the whole run from 239 mm above the row to 207 below it (means over the
  run), the potential the same, 2,000 mm, on both sides: the biome's threshold falls on the rain
  front the belts' factor draws along 20 S, the front `RainGeometryTest` records at 2,430 km.
  Pooled with the other two seeds' 194 and 187 km the deserts' edges stand at 342 km against main's
  311 (recorded; W2d and W2e armed it), the 250 mm isohyet's at 491 against 487. The run is a
  threshold crossing on a slowly varying field laid along one row, so it moves by a third on any
  change of the rain; the cause is the belts' factor, not the exchange of the lap (W2e's tree reads
  497 km). 2026-10-18, W2f. Traced at W2h: there is no belts' factor in the climate since C1b2;
  the front at 19 S is the half about January's boundary-layer wind turning from the summer cell's
  monsoon westerlies to its trades inside the cell, the surface wind's zonal part 1.08 to 0.05 m/s and
  the circulation's 0.23 to -0.94 over rows 613 to 615 at seed
  7's columns 257 to 268, where the column's rain falls from 2,190 to 151 mm in two rows; its
  latitude is the column's carried cell (`LocalCirculation.zonalSineOf`), which a broad continent's
  uniform land share holds on one row. With the cells' edges by sector (W2h) the desert's edge there
  runs 239 km along a row against 644, and the deserts' edges pool at 292 km against main's 311,
  armed (`RainGeometryTest`); the rain's front itself still runs 2,321 km along 18.4 S (2,430 at
  W2f), recorded. 2026-10-18, W2h.

<a id="note-1065"></a>

- **Lakes of a few cells come and go with any change of the rain (W2f, recorded).** The pieces
  guard (`LakeBodyTest`, armed at W2e) finds two lakes of 6 and 3 cells in two pieces each on seed
  42 once the rain moves by a few tenths of a percent, and the dry basin on seed 1 keeps a lake that
  is not marked endorheic (`LakeWaterBalanceTest`, armed at W2e). Both were recorded at F1, armed
  at W2e and are recorded again. What decides them is a few cells at the margin of a hollow's
  saddle (H1 found a three-cell lake whose surface stood at the ground of the one cell between its
  two hollows, to the sixth place), which no chunk's rain can be asked to leave alone; a margin in
  the lake stage would let the guards stay armed. 2026-10-18, W2f.

<a id="note-1073"></a>

- **The ice sheets' thickest moves by up to 44% on a few tenths of a percent of the rain (W2f,
  recorded).** `IceSheetTest`'s thickest sheet, a recorded failure against Earth's, reads 5,094 to
  7,352 m on seed 7, 4,782 to 5,323 on seed 42, 6,380 to 6,415 on seed 718106 and 6,362 to 6,501
  on seed 59758 between W2e's ground and this one's. Not traced; the record holds the failure, not
  the number. 2026-10-18, W2f.

<a id="note-1106"></a>

- **The boundary layer's rain steps along a row where the surface wind reverses (W2e, rule 13,
  measured).** At 512 rows seed 42's southern continent shows the rain in east-west streaks near 57.5
  S, at row 419, where the surface wind's zonal mean turns from the westerlies to the polar easterlies
  along the whole row: the boundary layer's sweep turns there, and its air north of the row is the
  westerlies' marine air at saturation where south of it the easterlies' air stands at 0.4, so its
  rain steps across the row. The turn's latitude is the zonal circulation's own, the same on every
  longitude (the entry "The air above the boundary layer blows the circulation's zonal wind", F1:
  the cells' edges are row-uniform). At 1,024 rows `RainGeometryTest`'s longest front along a row
  reads 895, 802 and 2,412 km on seeds 42, 969495 and 7 (6d5257e2: 1,480, 1,497 and 2,396), at 66 N,
  13 N and 19 S, and at the polar front 895, 609 and 602 (926, 1,049 and 744), all recorded; the 57.5
  S streak is shorter than these and is not the clause's. The cells' edges by longitude are what
  would bend it. 2026-10-17, W2e. Traced at W2h on seed 42 at 512 rows, columns 760 to 880: in the
  half about July the surface wind's zonal part passes through zero between rows 413 and 416 (55.4
  to 56.4 S) at every one of those columns, the boundary layer's water falls from 1.95 to 0.77 mm
  across it at column 780 and the column's rain from 423 to 128 mm, all within three rows; the
  half about January's westerlies carry no such turn there, and the streaks westward of the wet
  east coast are the boundary layer's plumes on a wind that blows along the rows. W2h's cells end
  at each sector's own baroclinic onset and the polar front moves with them, by 0.6 to 4.8 degrees
  round the planet (`LocalCirculationTest`), but under a degree across this continent, whose land
  share is uniform at the edges' latitudes: the streaks are unchanged in the renders at 512 rows
  (notes, renders-h). What would bend them is the eddy-driven jet and the polar front placed by the
  sector's own baroclinicity at the jet's latitude (the storm tracks Williams, Wilson and Hughes
  2007 locate at the local Eady growth rate's maxima), not at Earth's belt width from the cells'
  edge (`HadleyCirculation.Belt`; the entry "Every term of the climate that knows only latitude").
  2026-10-18, W2h.

<a id="note-1131"></a>

- **The 512 census on W2e's ground (recorded, not traced).** `GeometryExpectations` goes from six
  known entries holding ten instances to twelve holding twenty-one. Gone: W2d's biome edge along a
  row on seed 99 at (226,74), seed 7's polar isohyet facet at (861,2), seed 1234's contour arc at the
  seam and its aligned isohyet at (106,508). New: one round margin each on seeds 7 at (860,42) and 99
  at (69,35), an arc in the ice surface, the terrain contours and the peoples' borders at one place,
  an ice sheet's edge (the entry "The ice surface's arcs in the 512 census"); seed 42's ice arcs go
  from two to four, and its drawn coast holds an arc at (298,457), 70 S, beside them; the polar
  isohyets of seeds 7 and 1234 run along rows 0 to 4 and 507 to 511, three aligned sides and two
  facets each (the entry "The rain on the polar rows is the ground's relief round a pole"). The ice
  and the polar rows are where the rain's change moves a threshold. 2026-10-17, W2e.

<a id="note-1141"></a>

- **The wetter interiors fill their basins, and the ice moves with them (W2e, recorded).** Where the
  deserts were the land rains now, and the closed basins hold more: lakes cover 0.0253 of the
  standard worlds' land at 512 rows against the bar of 0.0167 (`GroundTextureTest`, recorded; 0.0149
  at W2c); seed 718106 starts with a lake of 6.7 times the Caspian's share, the notch takes it to 5.8
  and its world keeps 0.81 of its water, and seed 7's starts at 2.9 and falls under it
  (`OutletIncisionTest`, recorded; the clause that wants two seeds starting over-large is armed);
  the fill after the notch stands 141% as deep as the control's (73% at W2d); the drowned interiors
  pool 4.72 times the Caspian's share, seeds 99, 42 and 7 at 2.86, 2.70 and 1.01% of their land
  (1.57 at W2d). The ice: the thickest sheets stand 6,380, 6,362, 5,094 and 4,782 m on seeds 718106,
  59758, 7 and 42 (6,959, 7,492, 6,117 and 5,594), the ice covers 25.5% of the land at 256 rows
  (24.4%), and 2.6% of the cold dry interior stays ice sheet against the 2% bar (`SnowBalanceTest`,
  recorded); the iced zone holds 2.41 times temperate country's lakes (2.28). The frozen sea takes
  under twice its rain with the ice off on seeds 7 and 42 (1.76 and 1.96, `SeaIceTest`, recorded):
  the free troposphere carries its water over the pack whatever the sea under it gives the boundary
  layer, and the frozen sea still rains five to six times less than the open sea beside it. The
  lowstand leaves 1.34 times the estuary mouths against 1.5 (`SeaLevelHistoryTest`, recorded); seed
  718106 keeps one channel cell below its receiver (`ReceiverClampTest`, recorded, the same untraced
  cell); one basin of six cells on seed 1234 is handed 1.05 times the rain reaching it (`LakeBodyTest`,
  recorded; the entry "The basins' accounting at the float's last place"); seed 7 holds one course of
  a single cell of land into water (`RiverCourseTest`, recorded); seed 42's frozen north holds a lake
  of 21 cells along a row at (784,21) where seed 7's is gone (`StraightRunTest`, rule 13). Each is
  the ground's and the ice's answer to the rain; none traced further. 2026-10-17, W2e.

<a id="note-1171"></a>

- **The windward percentile on a wider planet (W2e, recorded).** `PlanetWidthRainTest` reads the
  land's 99.5th percentile on the 24,000 km planet at 2.05 times the stock 12,000 km planet's against
  a bar of 1.55, the stock seeds' own spread. The wide planet is no wetter than on 6d5257e2 (3,221,
  5,011 and 2,804 mm against 4,766, 4,114 and 3,009 on seeds 42, 969495 and 7 at 256 rows); the stock
  planet's wettest land is drier, seed 969495's 3,613 mm gone to 1,844 with its wet spot, and the
  three seeds stand closer together, so the bar fell from 2.55. From half to twice the width the
  percentile moves 1.7 times where it moved 2.6; the land's mean holds (0.74 and 1.63 times on
  6d5257e2, 1.12 and 1.68 now, bar 3.36). The windward coasts' rain still grows with the planet:
  the Hadley cells narrow on the wider planet (A1-6b). 2026-10-17, W2e.

<a id="note-1228"></a>

- **Clauses W2c's sea and cloud moved (recorded).** The pooled ice share of land on the snow
  balance's seeds rose from 22.79% to 24.39% against Earth's 10.1 (`SnowBalanceTest`): the ITCZ
  cloud's longwave taken back out of the law's global mean costs the extratropics 2.1 W/m2, 0.4 to
  0.5 C at 50 to 70 degrees on Earth's land, and seed 7's marginal band then falls under the
  thousand cells its claim needs, as seed 99's had, so two seeds carry one against three. July's
  convergence line stands 7.4 degrees inland pooled against Earth's 7.8, seed 7's over land at 16.1 N
  (`LocalCirculationEarthTest`; 3.7 on TH1-2c's worlds). The polar wind's control passes on the
  synthetic continent, 1.73
  against 2.39 m/s (`PressureWindPoleTest`). In the drawing, 283 drawn courses end in narrow sea
  with no seaward step against W2b's 187 (`DrawnRiverMouthTest`), 34 cells of seed 969495 draw less
  green under more cover (`SatelliteStyleTest`, 26), and a steppe stands 15% of the way from the
  desert to the forest in the Scroll style (`ClimateTintTest`, 19%). The pooled largest drowned
  basin stands 1.74 times the Caspian's share, seed 99's interior drowned over 2.2% of its land
  (`OutletIncisionTest`, armed at W2b), and no seed starts with a lake over the Caspian's share, so
  the outlet is not seen taking one down; seed 59758's largest lake at 1,024 rows stands 4.89 times
  the Caspian's share, the pool over two seeds and three grids 1.34 (`OutletResolutionTest`, armed
  at A1-6c). None traced. 2026-10-17, W2c.

<a id="note-1267"></a>

- **Courses stop in narrow sea the seaward route does not carry on (W2b, recorded).** On W2b's ground
  `DrawnRiverMouthTest` finds 187 drawn courses over the standard worlds at 512 rows that end on a
  narrow-sea cell with no seaward step (seed 42: 8 at Earth's density and 57 at every course, the
  rest of its 10 and 62 on the ice sheet with no flow target; seed 99: 5 and 110), where RM1's ground
  had none: the passages the sea channels open are not all joined to the sea the map draws. Not
  traced. 2026-10-16, W2b.

<a id="note-1273"></a>

- **Four drawing pins W2b's ground and rain move (recorded).** The drawn rivers' confluences widen
  their trunk at 56.2% on the worst seed where main's widened at 96.6% (`RiverWidthTest`, C1b's
  finding that dry branches add too little water): the drier land's branches carry less. Seed 7's drawn coast can be checked at 944 of
  its 1,912 vertices, a hair under half (`CoastLineTest`; those checked keep within the bound); the
  gallery ground's tenth percentile of land slope reads 0.066 against the engraving's floor of 0.06
  (`ReliefShadingTest`); and 26 cells of seed 969495 draw less green under more cover in the
  Satellite style than the truncations allow (`SatelliteStyleTest`), not traced. 2026-10-16, W2b.
  W2c's ground clears two of them, both armed again: seed 7's coast can be checked at 948 of 1,890
  vertices and the slope's tenth percentile reads 0.059. 2026-10-17, W2c. W2d's ground takes seed
  7's coast under half again, 936 of 1,879, recorded. 2026-10-17, W2d.

<a id="note-1283"></a>

- **The geometry census on W2d's ground (recorded, not traced).** At 512 rows the known entries go
  from five holding seven instances to six holding ten: seed 7's terrain crease at (900,21) and its
  isohyet's aligned side at (928,3) are gone, and a polar isohyet facet at (861,2) stands in their
  place; seed 42's ice surface holds a second arc at (650,493) and seed 99's a fourth at (706,492);
  new are an arc in seed 1234's terrain contours at (1022,471), at the map's seam, and a 70-step
  biome edge along the grid on seed 99 at (226,74), 64 degrees north. The ice and the polar rows are
  where the rain's small changes move a threshold; the biome edge wants its own look. 2026-10-17, W2d.

<a id="note-1290"></a>

- **The deep tier on W2d's ground (three recorded, two armed).** Recorded: the iced zone holds 2.28
  times temperate country's lakes against 2.5, the ice still taking cold country's lakes from 0.38
  to 2.39 per 10k cells (`GlaciationTest`); no candidate's sheet fills a third of its disc near its
  dome, so the flow clause reads none (`IceSheetTest`); and one lake of 21 cells in seed 7's frozen
  north at (901,10) on 512 rows runs 20 cells along a row (`StraightRunTest`, rule 13). Each is the
  ice's answer to a provisional climate whose return moved; not traced further. Armed: no world
  keeps a lake over the Caspian's share in `OutletIncisionTest` (`OutletResolutionTest`'s pool at
  1,024 rows reads 1.26 times it, from 1.34, recorded), and the deserts end along a row at 298 km pooled against main's
  311 (`RainGeometryTest`). The rain's straight fronts along a row read 1,480, 1,497 and 2,396 km
  (1,480, 1,337 and 2,414 on W2c) and at the polar front 926, 1,049 and 744 (961, 895 and 689):
  seed 969495's longest front moved from 31 N to 30 S and is longer, recorded. The drowned
  interiors pool 1.57 times the Caspian's share, from 1.74, seed 99's at 1.97% of its land
  (`OutletIncisionTest`, recorded). 2026-10-17, W2d.

<a id="note-1303"></a>

- **The geometry census on W2b's ground.** 138 known entries and 412 instances where main had 137 and
  413: seed 7's ice-surface arc is gone and the two isohyet entries along seeds 7's and 1234's
  edge rows hold one instance each where they held two; new are a crease in seed 42's terrain
  contours at (246,196) and an arc on seed 1234's ice surface at (124,492). Not traced. 2026-10-16, W2b.

<a id="note-1332"></a>

- **The fronts along a row after the circulation by longitude (F1, rule 13).** The longest straight
  front reads 1,137, 1,250 and 1,109 km on seeds 42, 969495 and 7 at 1,024 rows (A1-6c 2,116, 2,133
  and 3,348; bar 600; `RainGeometryTest`, re-recorded). Seed 42's lies at 26.6 S along an east-west
  peninsula whose length the front follows, wet against the dry sea north of it and the drier
  mainland south, where A1-6c's tree drew shorter runs. The others are not traced. The cells'
  edges are still the zonal circulation's, where baroclinic eddies take over, so the descent at each
  edge is row-uniform; edges by longitude, from the sector's own temperature gradient, are the next
  step that would bend them. 2026-10-12, F1.

<a id="note-1373"></a>

- **The clauses F1's ground broke (F1).** Recorded as known failures, each untraced: seed 7's and
  seed 42's continental shelves hold 89.4 and 89.2% of the near-coast water above the break against
  90% (`ContinentalShelfTest`, armed at A1-6c); seed 42's lake 21 in two pieces at 512 rows
  (`LakeBodyTest`); the sample's cold-current coast 59% wetter with the currents on, 355 mm against
  223 (`CurrentFeedsRainTest`, armed at A1-6c); one ice-made lake a straight one-cell line on each of
  seeds 42 and 7 at 1,024 rows (`GlaciationCombTest`, rule 13); no candidate's sheet filling a third
  of its disc near its dome, so the flow clause reads none (`IceSheetTest`, the everyday tier's M1
  control finding the same); seed 1's dry sample full to its spill again (`LakeWaterBalanceTest`,
  armed at A1-6b; M1's scan re-picks it); the summer's pooled inflow onto the subtropical continents'
  coasts +0.09 m/s against a bar of +0.10 (`PressureWindTest`); two seeds carrying a marginal snow
  band where the clause reads three (`SnowBalanceTest`).
  Armed, each passing on F1's ground: the interior's rain spreads within Earth's factor
  (`PressureWindTest`, C1b2's), the deserts' edges along a row pool under main's (`RainGeometryTest`,
  A1-6b's), and no standing water is a ruled bar (`StraightRunTest`, M1's). 2026-10-12, F1.

<a id="note-1387"></a>

- **The 512 census after F1 (rule 13).** `GeometryGuardTest` records five known entries and seven
  instances on the four standard worlds against A1-6c's ten and seventeen: gone are the right angle at
  (327,255) on seed 7 that three layers read, the crease in seed 7's lakes, the isohyets along seed
  42's first row and seed 1234's isohyet facets; seed 7's and seed 1234's isohyets along their polar
  rows fall from three and four instances to two each; new is an arc in seed 99's terrain contours at
  (156,30), beside the ice surface's arc at (156,29) that moved there. Not traced. 2026-10-12, F1.

<a id="note-1455"></a>

- **Seed 42's lake field at 55 to 65 S is the erosion's ground (A1-6c, traced).** On A1-6b's seed 42
  at 1,024 rows, 11.4% of the land at 55 to 65 S holds lakes (5.0% at 45 to 55 S, 1.7% at 55 to 65
  N). A priority flood of the erosion stage's own height from the sea finds 20.7% of the land there in
  closed depressions, mean depth 0.0095 of the relief, against 2.2 to 7.5% at the other high
  latitudes and 2.8% in the tropics; the sea stage deepens them threefold (22.4%, mean 0.028) and cuts
  1.7% of the land, 7.6% of it under ice. So the hollows are the erosion's, left by its provisional
  climates' rain on that ground (677 mm a year there), and the ice deepens what the erosion left; the
  rivers' water balance fills about half. Not traced into the erosion. 2026-10-12, A1-6c.

<a id="note-1463"></a>

- **Two of seed 1234's basins are handed far more rain than reaches them (A1-6c).** On A1-6c's ground
  at 512 rows, `LakeBodyTest` finds a basin of 8 cells handed 714.99 times the rain reaching it
  (175 against 0.245 mm-cells) and one of 35 cells 163.69 times, in dry country, far past the float's
  last places at the map's largest runoff: the basins' own accounting, as A1-1's 59-cell basin was.
  Recorded, not traced. 2026-10-12, A1-6c.

<a id="note-1476"></a>

- **The 512 census after A1-6c (rule 13).** `GeometryGuardTest` records ten known entries and
  seventeen instances on the four standard worlds against A1-6b's four and thirteen: new are a right
  angle at (327,255) in seed 7, one cell read alike by its ice-sheet ground, its ice carving and its
  peoples' borders; a crease in seed 7's lakes at (945,4); isohyets straight along seed 42's first
  row; arcs on the ice surface of seed 99 at (251,50); and seed 1234's isohyets along its polar rows
  one instance more. Seed 7's ice-surface arcs fell from four to one. The polar isohyets are the
  ground's relief round a pole (the first entry); the right angle and the crease are not traced.
  2026-10-12, A1-6c.

<a id="note-1492"></a>

- **What the closed air-sea loop moved in the deep tier (A1-6c).** Recorded, each a consequence of
  the sea evaporating nearer Earth's and of the atmosphere reading the sea's anomaly, none traced
  further. The shipped march's wettest two degrees of open ocean within 20 degrees stand at 3,345 mm
  at 512 rows, 1.14 times GPCP's 2,922, and the convergence closure, which would take a tenth of it,
  stands nearer (2,983; `MoistureBudgetTest`); it stays off, since the ascent already condenses that
  convergence. Seed 969495's northern winter ridge stands at 24.9 degrees, a row inside the bar's
  25, and seed 42's southern jet moves from 40.7 to 50.7 degrees between its winter and its summer,
  just past the ten allowed (`MeanCirculationEarthTest`). The bare-ground control of the channel
  heads stopped failing here (its pooled curve flat from the semi-arid class up, 0.0209, 0.0209 and
  0.0207 per kilometer); that no longer holds. Measured 2026-12-18 at a6d5c379, 512 rows: both
  tests of `ChannelInitiationControlTest` pass, and with the cover term off the drainage density
  peaks in the humid class on all four seeds (humid over semi-arid 1.06, 1.87, 1.39 and 1.13 on
  seeds 7, 42, 1234 and 99), so the control fails the clauses as it should. The summer contrast
  across the west coasts stands at 0.41 of Earth's, from 0.46 (`CoastContrastTest`). 2026-10-12, A1-6c.

<a id="note-1533"></a>

- **Fronts along a row at the ITCZ's edges (A1-6b, rule 13).** `RainGeometryTest`'s longest
  straight front now stands at the tropics' edge, 1,984 km at 12.9 N on 42, 1,468 km at 13.1 N on
  969495 and 3,069 km at 14.5 N on 7 (A1-6a's 2,471 at 34.4 S, 1,402 at 62.8 N and 1,499 at 5.9 N):
  the July half's rain ends along the poleward edge of its rising branch. Recorded. 2026-10-11, A1-6b.

<a id="note-1537"></a>

- **The rain still ends along a row at the polar front (A1-6b, rule 13).** The front now moves with
  each half's jet (seed 42's at 62.4 N and 56.4 S in July) and the march carries water across the
  wind's reversal, and the longest straight front at 55 to 70 degrees fell from A1-6a's 1,123 km at
  57.6 S, 1,402 at 62.8 N and 981 at 61.8 N to 904 km at 63.9 S, 694 at 67.1 N and 680 at 63.5 N,
  still over the 600 km bar (`RainGeometryTest`, recorded). Not traced further. 2026-10-11, A1-6b. **Traced at PF**: the march
  passed no more than one row's water across a line where the zonal wind turns, now mended; the
  longest front reads 426, 88 and 541 km on seeds 42, 969495 and 7, and the clause is armed.

<a id="note-1544"></a>

- **Rain piles onto the polar rows (A1-6b, rule 13).** On seed 969495 at 1,024 rows the zonal-mean
  rain rises from 113 mm at 83 S to 1,007 mm on the last row, a straight wet band along the map's
  bottom edge in the rain view, fainter in A1-6a's render; on 42 it rises from 84 to 170 mm. Over
  the last dozen rows of 969495 the solved surface wind's zonal mean blows toward the pole at 0.01
  to 0.27 m/s, where the circulation's own meridional wind goes to nothing at the pole, so the
  boundary layer converges water onto the pole's cells, whose zonal wind is near calm. The geometry
  census at 512 rows sees it: isohyets straight along rows 1 to 3 and 507 to 511 of seeds 7 and
  1234 for 104 to 188 cell widths (`GeometryFindings.ISOHYETS_ALONG_ROWS`). Not traced.
  2026-10-11, A1-6b. **Traced at A1-6c** to the ground's relief round the poles (the entry "The rain
  on the polar rows is the ground's relief round a pole"); the census's entries stand.
  2026-10-12, A1-6c.

<a id="note-1570"></a>

- **The ground under the seasonal circulation's rain (A1-6b).** The erosion's climate moved the
  ground. Lakes: 2.55% of the land pooled against Earth's 1.11% at this cell area (seed 42 4.41%, a
  lake field over its southern continent at 55 to 65 S; `GroundTextureTest`), lakes of 3.31, 3.66
  and 1.65 times the Caspian's share on 718106, 7 and 1234 that the notch does not halve
  (`OutletIncisionTest`), and seed 1's dry sample down to 493 cells, keeping water and no endorheic
  lake (`LakeWaterBalanceTest`). The shelf: 89.3% and 87.7% of the water within a shelf's width of
  seeds 7's and 42's coasts stands no deeper than the break, against 90% (`ContinentalShelfTest`).
  The ice: 25.23% of the land's cells pooled against twice Earth's 10.1% (`SnowBalanceTest`; by
  area 7.2 to 12.2% of the land at 512 rows), the sheets thicker (`IceSheetTest`: four over Earth's
  deepest sounding where two were, 6,758 to 8,739 m against 5,689 and 5,702), the level slabs larger (`GlacialBasinShapeTest`, 28 to
  60 cells against 27) and the troughs' lattice deeper (`GlaciationLatticeTest`, 43.7 to 51.6%
  against 30.2 to 41.9); the largest drowned interiors stand at 3.65 times the Caspian's share
  (A1-6a's 3.24; `OutletIncisionTest`). The desert's longest edge along a row pools at 396 km against main's 311,
  969495's at 630 km (`RainGeometryTest`). All recorded. 2026-10-11, A1-6b.

<a id="note-1584"></a>

- **The drawing's and the applications' figures on the seasonal circulation's ground (A1-6b).**
  Recorded, each a figure of the ground the new rain eroded: Scroll's steppe stands 15% of the way
  from its desert to its forest on the gallery's world, outside 25 to 75% (`ClimateTintTest`); the
  gallery's tenth percentile of land slope is 0.048 against the engraving's 0.06 floor
  (`ReliefShadingTest`); 954 of seed 7's 1,949 drawn coast vertices stand where the ground and the
  mask agree, a hair under half (`CoastLineTest`); seed 42's widest drawn river at 512 is 2.44 px,
  more than a hundredth under the full pen, so the pen reads as not doubling with the sheet
  (`RiverWidthTest`); the largest lake pooled over six grids is 1.98 times the Caspian's share,
  seed 59758's at 1,024 rows 7.24 (`OutletResolutionTest`); and 20 open-sea cells come back above
  the stated sea level, against 12 (`DataExportTest`). 2026-10-12, A1-6b.

<a id="note-1594"></a>

- **Controls the circulation took a lever from (A1-6b).** `GridShapeTest`'s doubled slant moves
  neither the deserts nor the rain past the spread, since `meridionalWindShare` now sets only the
  Ferrel and polar legs and the Hadley cells' meridional wind is their own continuity's.
  `SeaIceTest`'s frozen cells take 1.93 and 1.88 times their rain with the ice off on seeds 7 and
  1234, under the two asked. `PlanetWidthRainTest`'s wettest land on the 24,000 km planet is 1.62
  times the 12,000 km planet's, over the seeds' 1.42: the cells' extent goes with the thermal Rossby
  number, the inverse square of the radius, so the bar's premise that a planet's size moves the rain
  no more than the seeds differ no longer holds. `CurrentFeedsRainTest`'s cold coast is back but two
  cells long, 19.7% wetter with the currents on, and the warm coast 1.4% drier. All recorded.
  2026-10-11, A1-6b.

<a id="note-1613"></a>

- **The census on the circulation's ice (A1-6a).** The geometry census's known instances went
  from M1's twelve to seventeen: new are seed 1234's ice surface and terrain contours (four and two
  facets about (55, 498), three and two arcs of 173.5 degrees about (134, 488) and (544, 33) at 512
  rows), seed 42's ice-surface arc (123.8 degrees about (914, 20)) and a right angle in seed 42's
  peoples' borders at (656, 460); gone are the creases in seed 7's ice, biome edges and peoples'
  borders and in seed 42's ice, seed 7's three ice arcs (one new at (788, 27)), and seed 99's ice arc and aligned
  biome edge. The ice's are `IceSheet`'s shape on the snow the new circulation
  brings; the right angle is not traced. 2026-10-11, A1-6a. **At A1-6b** the census at 512 rows holds four
  known entries and thirteen instances against A1-6a's ten and seventeen: every ice, terrain,
  biome, anomaly and peoples' entry above is gone but seed 7's ice-surface arcs, now four (187.5
  degrees about (776, 24)), and three new isohyet entries on the polar rows (the entry "Rain piles
  onto the polar rows"). 2026-10-12, A1-6b.

<a id="note-1635"></a>

- **A rift drawn as a straight line down seed 42's southern continent (A1-6a, rule 13).** M1's
  atlas of seed 42 at 1,024 rows shows a nearly straight north-south line from about 30 S to 85 S
  near column 1,400. It is a continental rift (`BoundaryClass.CONTINENTAL_RIFT`) on a plate
  boundary that drifts only from column 1,396 to 1,438 over rows 696 to 990, about 5,900 km on a
  bearing within five degrees of the meridian: the plates' height steps by 0.04 to 0.08 of the
  field across it on every row, the eroded relief keeps the step, and a trunk river of about
  950,000 cells of catchment runs down the valley beside it. The cause is the plate stage, the
  partition's straight edge with the rift's profile laid along it; the climate draws nothing of it.
  2026-10-11, A1-6a.

## Earlier climate and circulation tests

<a id="note-2551"></a>

- **Dry branches add too little water to widen their trunks (C1b; armed at TH1-1, recorded again at PF, seed 1234 at 98.3%).** The drawn network's discharge is the annual runoff, which has no floor, so on seed 1234 at 512 rows 15.9% of confluences draw the trunk no wider than its larger branch: the branch's share of the trunk's water is under the float's last digit of the pen. A C1b known failure in `RiverWidthTest`. A pen that reads the storm weight (`Runoff.annualWeightMm`), which is what cuts the channel, or one with a floor on the ground, is the question; the discharge itself is right. 2026-10-08, C1b.

<a id="note-2552"></a>

- **A world six degrees colder is no drier (C1b).** `AbsoluteRainfallTest`'s arid config (global mean 6 degrees colder, a glacial maximum's depth) carries 4.67% desert at 256 rows against the lush config's 5.26%, where Earth's glacial deserts were wider than today's; a C1b known failure. Why was not measured: the colder world's sea evaporates less and its air holds less, and the ice and the biome's thresholds move with the cold too, and which of them wins here is the question. 2026-10-08, C1b.

<a id="note-2553"></a>

- **A pocket of water the ocean cannot reach survives the cut on seed 1234 (C1b).** `SeaLevelHistoryTest`: one body of 370 cells at 512 rows, under the enclosure cap, after the sea stage; which pass leaves it (the post-cut outlet, the lowstand or the ice) was not traced. A C1b known failure. 2026-10-08, C1b.

<a id="note-2568"></a>

- **A summer's contrast across a west coast is half of Earth's, and no larger than an east coast's (A1-1).** Measured as Earth's is read (`CoastContrast`: a month's sea-level temperature less its latitude's mean, the land's extreme within 2,000 km behind a coast against the sea's in front), seeds 42, 969495 and 7 at 1,024 rows read 7.6 to 11.5 C across subtropical west coasts in their July (and 8.0 to 8.8 across the southern ones in January) against Nakamura and Miyasaka's (2004) 18 to 20, and 9.4 to 15.3 across east coasts, where Earth's read 2 to 8 (their Fig. 2d); in January the mid-latitude coasts read -11 to -14 against Seager and others' (2002) -15 to -27. The contrast is the energy balance's land column less its marine column at that latitude and little else: the sea beside a subtropical west coast stands only 0.4 to 0.9 C under its latitude at its coldest, where the reanalysis puts the California and Canary Currents' air 6 to 10 C under it. Audited at A1-1 and not the causes: the columns' zonal exchange (the land column already swings 26.2 C at 30 to 40 degrees against Earth's interiors' 24 to 26, and the contrast equals the column gap) and the marine blend (it withholds 2 to 35% of the gap at the land's warmest point, 4 to 27% on most coast sets). What is missing, in order of size: the cold eastern-boundary sea, which the ocean stage's anomaly does not make (upwelling and equatorward advection under the highs, and the stratus over them: Nakamura and Miyasaka cite Klein and Hartmann 1993 for the stratus and Seager and others 2003 for the air-sea interaction that keeps the sea cold, neither read here); and the desert's own heat, since one land column carries wet and dry land alike and the Sahara's sensible heating is the same land as the Congo's. The first belongs to the ocean and to the atmosphere's marine-air and feedback chunks (the design's 4 to 6), the second to a land surface with its own Bowen ratio. `CoastContrastTest` records both clauses as known failures. 2026-10-09, A1-1.

<a id="note-2573"></a>

- **An ice-made lake drawn as a straight one-cell line (A1-1, rule 13).** With A1-1's larger ice, seed 718106 at 1,024 rows carries two lakes and seed 42 one that are a straight one-cell line along a D8 bearing (`GlaciationCombTest`), the defect K2 recorded and C1b2's ice had cleared: a trough cut down a flow path rather than a valley the ice found. The ice's comb grows with it: the share of the world's water the ice adds as parallel bars reads 5.33% on seed 718106 and 3.40% on seed 42, where C1b2 recorded 2.04% on 718106 alone (`GlaciationCombTest`'s known failure, re-recorded). Not traced; a known failure. 2026-10-09, A1-1.

<a id="note-2574"></a>

- **The lakes after A1-1's ground.** The provisional climate's new seasons moved the ground, and two lake clauses C1b2 had armed fail on it, each recorded as a known failure and neither traced: seed 99's world at 512 rows keeps 0.59 of its water when its over-large lake's outlet is cut (`OutletIncisionTest`), and seed 1234's lowstand leaves 109 estuary mouths against 112 without it (`SeaLevelHistoryTest`). On the same ground C1b2's lake in two pieces is gone (`LakeBodyTest`, armed), and so is C1b2's seed 1234, where the annual mean separated the marginal band's wet and dry quarters better than the snow balance (`SnowBalanceTest`, armed; seed 99's band now holds too little land to read, and the clause asks three seeds of four). 2026-10-09, A1-1.

<a id="note-2575"></a>

- **One world's coast projects further one way than its length allows (A1-1).** Seed 99 at 512 rows reads 0.94 against three of its own spreads, the four worlds 1.00 together (`GroundIsotropyTest`), as at K2 before C1b2 armed it; the ground moved with the provisional climate. A known failure; on TH1-2c's worlds every seed's coast is past its spread, 1.24 to 1.44 and 1.32 together. 2026-10-09, A1-1.

<a id="note-2580"></a>

- **A dry edge along a row on seed 969495 (A1-2, rule 13).** With the pressure smoothed and differentiated on the sphere, seed 969495's 250 mm isohyet runs 734 km straight along 42.6 N across a continent's interior at 1,024 rows (main 505), where the rain falls from 1,274 to 37 mm over twelve rows at every one of its columns: a zonal gradient the belts set, which the regional wind may no longer break up there: the Gaussian is 970 km east-west on the ground at that latitude where the cell-counted box was 715. The other two seeds' edges shortened (447 against 487, 407 against 470), pooled 529 against main's 487 (`RainGeometryTest`, a known failure). Untraced beyond that; the solved atmosphere's stationary waves are what should break such a band. 2026-10-09, A1-2. **Armed at A1-5**: the rain from the coupled atmosphere's vertical motion brings the pooled edge back under main's (`RainGeometryTest`). 2026-10-10, A1-5.

<a id="note-2581"></a>

- **Only two seeds carry a marginal band for the snow balance's claim (A1-2).** `SnowBalanceTest`'s *at the same temperature, ice is where the snow is* reads the claim on each seed with a thousand cells or more of land at a summer of -6 to -3 C; seed 99 fell under it at A1-1 and seed 1234 at A1-2, so the claim is read on seeds 7 and 42 alone, where it holds (wet 99.4 and 100% iced, dry 0.0%). A known failure; the fixture wants a third seed with the band. 2026-10-09, A1-2.

<a id="note-2582"></a>

- **Two Earth-likeness clauses fail on A1-2's ground (A1-2).** `EarthLikenessTest`: humid country carries 1.01 to 1.03 times the channel per unit of land that semi-arid country does on seeds 7, 42 and 1234 (1.01 pooled), where Moglen, Eltahir and Bras (1998) put it below one; and the pooled lake-size exponent is 0.825 over 421 lakes against Downing and others' 1.06 +/- 0.15. Both passed at A1-1 and are recorded in the clause's known failure; the first stands within a few percent of its bar. Untraced. 2026-10-09, A1-2.

<a id="note-2594"></a>

- **A coast's step rings at the coarse grid's scale (A1-4, rule 13).** `CoarsePeriod` reads its standard error over lines since A1-4, each line against its neighbors within a coarse period, because one row's coast or front made a phase of its own when the error was counted cell by cell. Read that way, A1-2's continent step carried down through the forcing's filter and up again shows the coarse grid down the map, x1.095 against a bar of 1.071 (`AtmosphereRemapTest`, a known failure; along the map x1.005, and the smooth bump passes at x1.047 against 1.048): the 1.67% overshoot the filter leaves rings at the coarse grid's own wavelength. The boundary layer's pressure and vertical motion carried up through the same filters pass with room (x1.000 to x1.003 against 1.003 to 1.023). A wider forcing filter or a smoother step reading is the place to start. 2026-10-09, A1-4.

<a id="note-2595"></a>

- **The 512 census after A1-4 (rule 13).** `GeometryGuardTest` records twelve violations on the four standard worlds against nine at A1-3: new are a right angle in seed 7's realm borders at (968,108), a right angle in seed 42's biome edges at (605,422), a side of seed 42's sea temperature anomaly 62 cells straight along row 247 at column 959 (the standing finding *the sea temperature anomaly runs straight along rows*, on the equatorial water the eddies' stress now drives), seed 7's ice surface with three arcs where it had one, and seed 1234's terrain contours with the arc its ice surface carries, moved to (835,50); seed 99's two ice arcs and its contour arc are gone. Untraced; the climate's new wind moved the ground through the provisional climates, and the ocean through its stress. 2026-10-09, A1-4.

<a id="note-2596"></a>

- **The everyday tier's clauses the new ground broke (A1-4).** Recorded as known failures, each untraced: seed 42's shelf off east- and west-facing coasts holds 88% of its band against the clause's nine tenths (`ContinentalShelfTest`); the gallery cone has 37 of 360 bearings floored again (`ReliefShadingTest`, armed at A1-2); the four seeds' desert shares stand 1.46 times apart against 1.5 (`AbsoluteRainfallTest`, armed at A1-2); the land gives back 0.514 of its rain against Earth's 0.645, x0.80 (`RainAgainstEarthTest`, held since C1b2), with the wetter land. Armed: the land's rain against Earth's (x1.14, recorded at x0.55 since C1b2) and the engraving's slope floor (recorded since K2). The ice-flow control's seed 17 now holds 8 cells near its dome, under the third of its disc the clause reads, so the control takes the first of the clause's seeds whose sheet has a dome (`IceSheetTest`). 2026-10-09, A1-4.

<a id="note-2597"></a>

- **The deep tier's clauses the new ground broke (A1-4).** Recorded as known failures, each untraced: seed 1234's windward flank multiplies its share of the stream-power law's rate by 1.54 under the 1.57 the law asks (`ClimateFedErosionTest`); the cold sample coast rains 501 mm with the currents on against 459 without, wetter where it should be drier (`CurrentFeedsRainTest`; the atmosphere does not see the sea's anomaly, and the march's evaporation does), armed since Fix 3b, and the warm sample coast 2.5% drier with them (40.6 to 39.6 mm), armed at A1-2; seed 42's sheet flows outward from its dome at 65.9% and 66.6 degrees off radial against the 67% and 67.5 the clause owes (`IceSheetTest`); seed 718106's largest lake is 2.09 times the Caspian's share of the map, the land being wetter (`OutletIncisionTest`, armed at K2); and the author's world at 1,024 rows holds one ruled bar of standing water (`StraightRunTest`, rule 13, armed since Q2). Re-recorded: the ice's comb of parallel bars at 4.19, 3.77 and 2.11% of seeds 718106's, 42's and 7's standing water (5.67 and 2.85% on two seeds before; `GlaciationCombTest`), and the over-large lakes' water falling from 1.67 to 1.45% on seed 718106 and 1.60 to 0.95% on seed 7 with their outlets cut, where seed 99 kept 1.16 of 1.55% before (`OutletIncisionTest`). Armed, each passing on A1-4's ground: the realized cut read under the Courant bound (`ClimateFedErosionTest`), no ice-made lake a straight line (`GlaciationCombTest`), the doubled slant moving both the deserts and the rain (`GridShapeTest`), the convergence closure no nearer GPCP's band than the shipped march (`MoistureBudgetTest`), the lowstand's drowned valleys pooled and no pocket of unreachable water on seed 1234 (`SeaLevelHistoryTest`), and two seeds or more starting with a lake over the Caspian's share for the notch to take down (`OutletIncisionTest`). The monsoon clause holds: pooled over the four subtropical continents at 512 rows the warm half blows +0.23 m/s onshore and the cold half -0.83 (the belts alone +0.79 and -0.25), the eddies' highs over the continents taking from the summer's inflow (`PressureWindTest`). 2026-10-09, A1-4.

<a id="note-2608"></a>

- **The 512 census after A1-5 (rule 13).** `GeometryGuardTest` records sixteen violations on the four standard worlds against A1-4's twelve: new are arcs on the ice surface of seeds 42 (two, at (254,24)) and 99 (three, at (109,491)), seed 42's terrain contours' arc at (253,21) with its ice, a crease in seed 7's biome edges at (494,378) and in seed 42's sea temperature anomaly at (942,256); seed 7's ice arcs fell from three to one and the right angles in seed 7's realm borders and seed 42's biome edges are gone. The arcs are the ice profile's fans (the entry "The ice surface's arcs in the 512 census"), moved by the coupled rain's snow. Untraced. 2026-10-10, A1-5.

<a id="note-2609"></a>

- **Beads in the subtropical sea's near-zero rain (A1-5).** Under the solved descent the subtropical open sea rains nothing in each half on long stretches of a row, and the year's rain there, tens of millimeters, carries a regular ripple along the row (on seed 42 at 256 rows the saturated column, from the air's temperature, swings by a millimeter over six to eight cells, about 1,000 km): drawn with logarithmic contours, a chain of rings along a row (seen in the chunk's renders of seed 969495 at 15 S). The app's rain views draw these values a hundredth of their scale apart and do not show it. The ripple is in the marine air's temperature, before the atmosphere; untraced. 2026-10-10, A1-5.

<a id="note-2610"></a>

- **The everyday and deep tiers' clauses the new ground broke (A1-5).** Recorded as known failures, each untraced: seed 99's lake 17 in two pieces (`LakeBodyTest`, armed at A1-1); the gallery's land slope reading 0.07 against the engraving's floor of 0.06 (`ReliefShadingTest`, armed at A1-4); seed 7's cold-current coast sample gone, its water no longer 0.8 C under its latitude at 27 to 33 S under the ocean's stress from the new drag (`CurrentFeedsRainTest`; the clauses that read the coast wait for it); the lowstand's drowned valleys pooled at 1.36x against 1.5x (`SeaLevelHistoryTest`, armed at A1-4); the doubled slant moving no band's desert, the deserts being the solved descent's (`GridShapeTest`, armed at A1-4); the pooled largest lake 1.05x the Caspian's share, seed 42's at 256 and 1,024 rows over 1.5 (`OutletResolutionTest`, armed at C1b2). Re-derived by its own rule: `DeltaOutlineTest`'s straight bar, 1.1% between the square fans' 1.6% and the curved ones' 0.81%. Armed, each passing on A1-5's ground: the land's return against Earth's (x0.84), the seeds' desert shares 1.5 times apart, seed 1234's windward flank under the law, the cold dry interior's ice under 2%, seed 42's sheet flowing out from its dome, the 250 mm isohyet's row edge and the author's world's ruled bar. A test of three 128-row worlds outgrew the default minute and takes `PipelineTest`'s ten (`IceAcceleratorSwitchTest`). Under the deep tier's load `ScaleFreeTest` ran out of heap and `WorldDiskCacheTest` once read a different world from the cache's; each passed rerun alone. 2026-10-10, A1-5.

<a id="note-2611"></a>

- **H1's ground under the coupled climate: the clauses the merge broke (M1).** Main's H1 (Earth's hypsometry) and G2 (the coast on the waterline) met the branch's coupled atmosphere at M1. G2 moved no clause outside the drawing's records; every clause below fails on the merged tree and, except where its entry says otherwise, passed on main at H1 and, wherever the branch's tiers ran it, on the branch at A1-5; none is traced to which half of the pair moves it. Each is a known failure under an "M1:" finding, with its figure in its signature. 2026-10-11, M1.

<a id="note-2612"></a>

- **Lakes cover twice Earth's share of the land (M1).** Pooled over the five drainage seeds at 512 rows lakes cover 0.0238 of the land against Earth's 0.0111 at that cell area and an allowance of 1.5 times it (`GroundTextureTest`): seeds 42, 99 and 718106 hold 4.1, 3.5 and 2.6%, seeds 7 and 1234 0.6 and 1.0%. H1's filled sags are plains at their spill level, and plains at a spill hold the coupled rain; the over-large lake control in `OutletIncisionTest` reads one seed of six over the Caspian to begin with where it needs two, and its drowned basins below the cut pool 3.96 times the Caspian's share (seeds 42 and 99 at 2.7 and 2.4% of their land), the drowned interiors of H1's own entry ("The drowned crust lies in the interiors of the largest continents"). 2026-10-11, M1.

<a id="note-2613"></a>

- **The lake balance's samples want re-picking (M1).** `LakeWaterBalanceTest`'s samples were scanned at H1 on main's climate: under the coupled rain seed 1's dry basin stays full to its spill (100% of it, wanted under 50%) and seed 10's wet basin falls below its spill (2,560 of 3,440 cells). The scan over seeds 1 to 48 on the 12,000 km planet, outlet notch off and one epoch, is the rule that re-picks them; at the coupled climate's cost it is a run of its own. 2026-10-11, M1.

<a id="note-2614"></a>

- **No ice sheet fills a third of its disc near its dome (M1).** At 512 rows the candidates' sheets fill 31, 96, 41, 130 and 109 cells of the 513-cell disc about their domes (seeds 17, 718106, 59758, 7 and 42) against the third, 171, that `IceSheetTest` reads a dome by, so neither the flow clause nor its control has a dome to read. The sheets also stand thinner than on the branch (thickest 4,909 to 6,062 m against 5,683 to 6,388). 2026-10-11, M1.

<a id="note-2617"></a>

- **Rain and water along a row and a line (M1, rule 13).** The deserts' straightest edge along a row pools 365.68 km against main's 311.00 at 1,024 rows, and the 250 mm isohyet's 496.21 against 487.33 (`RainGeometryTest`, the second armed at A1-5); the 512 census finds a biome edge running straight east-west on seeds 7 (63 steps at (825,133)) and 99 (75 at (230,60)) against the smooth natural bar of 60.9 (`GeometryGuardTest`, the new finding "a biome edge runs straight along a row"); standing water runs in a ruled bar on the author's world (298405) at 1,024 rows (lake 17, 36 cells at (1522,98), 23 cells along a line and a cell off it) and on seed 99 at 512 (lake 1, 34 cells at (44,12)) (`StraightRunTest`, armed at A1-5); one ice-made lake on seed 42 at 1,024 rows is a straight one-cell line (`GlaciationCombTest`). Untraced. 2026-10-11, M1.

<a id="note-2618"></a>

- **The clamped incision leaves a channel cell below its receiver again (M1).** One cell each on seeds 718106 and 7 (`ReceiverClampTest`). K2's cell on seed 7 was never traced to a numerical cause, and its return is a finding to trace rather than a figure to keep; recorded so the tiers run. 2026-10-11, M1.

<a id="note-2619"></a>

- **The basins' accounting at the float's last place (M1).** A closed basin of six cells in dry country on seed 1234 is handed 0.761 mm-cells where 0.0168 reach it (`LakeBodyTest`), 1.5 of the float's last places at the map's largest runoff (5.74e6 mm-cells), where the clause allows one. Whether the floor should be the two sums' two places or the accounting double-counts is not traced. Seed 42 also holds one lake of eight cells in two pieces (lake 190). 2026-10-11, M1.

<a id="note-2622"></a>

- **The ice surface's arcs in the 512 census (A1-2, rule 13).** `GeometryGuardTest` finds a circular arc on the ice surface of seeds 7 (154.5 at (589,461)), 1234 (124.4 at (734,24)) and 99 (two, at (998,22) and (181,24), the first also in its terrain contours), recorded as known in `GeometryExpectations`; A1-2's wind moved the provisional snow and so the sheets. The arcs are the one-profile-per-source fans X1b handed to X1a. 2026-10-09, A1-2.

## Geometry and resolution

<a id="note-863"></a>

- **A row-straight edge between dry and green ground on seed 7 (S1 Satellite look).** On seed 7 at
  1,024 rows a desert meets green ground along a nearly east-west line about 290 rows into the
  window at (192, 256); Atlas draws the same edge, so it is the climate's drought or cover and not
  the drawing. Not traced. 2026-10-13, S1 Satellite look.

<a id="note-893"></a>

- **The drowned notches on a steep coast run along the rows (RM1, rule 13).** Seed 1's eastern
  coast at 2,048 rows, around sheet (1,340-1,410, 900-1,050), carries a comb of one-cell sea
  channels running due east, parallel, ten to thirty cells long: the valleys the erosion cut down a
  smooth east-facing slope, drowned. Since RM1 a drawn river runs down each, so the comb is drawn
  in river ink where it was drawn as threads of sea; the geometry census's river layer is where it
  will show. The cause is the valleys' own bearing on that slope (the coastal comb entries below),
  not the tracer. 2026-10-13, RM1.

<a id="note-1666"></a>

- **The geometry census's clauses at Earth's size that are the ground's, not the drawing's (G2).**
  G2 traced every clause the census makes on a drawn layer at the default planet (seeds 42 and
  969495 at 1,024 rows) to the operator that makes it; these five are in the fields, and the
  drawing only shows them:
  - **969495's isobath facet**, 55.5 cell widths (1,085 km) at 116.7 degrees about (105, 940): the
    5,000 m level line runs straight across plate 13, 145 to 183 cell widths from any boundary, on
    a floor rising about 600 m across ten cells. The drawn isobath is the floor's own level set,
    inked per cell from the cell's depth (`Isobaths.ink`), so the straight run is the sea floor's;
    which part of the plate stage's depth (the age-depth curve, the ridge geometry) rules it is not
    isolated.
  - **969495's plate-boundary facet**, 53.7 cell widths at 45.0 degrees about (1675, 527): the
    partition's own straight boundary.
  - **The sea temperature anomaly's aligned sides on both worlds**, 101 steps along row 529 on 42
    and 73 along row 503 on 969495: within three degrees of the equator the anomaly varies by
    under 0.05 C over 80 columns and by 0.5 C over three rows, a band along the rows that the
    ocean stage makes and the currents view colors cell by cell.
  - **42's terrain contours and ice surface, one arc**, 139 degrees of a circle 16.5 cells round
    about (1153, 1001): the ice sheet's surface wrapping an ice-free hollow (row 1001 carries no
    ice from column 1139 to 1155, on ground 259 to 1,406 m high); the map draws no contour on land
    and the census's terrain contours read the ice's surface over the sheet, so this is
    `IceSheet`'s shape.
  - **Round coasts the littoral grading makes**, now that the drawn coast no longer hides them under
    the grid's staircase: the drawn coast's arc on 7 and 99 at 512 rows and on 42 at Earth's size,
    124 degrees of circles 12.0 to 12.1 cells round, at the arc detector's floors (`Arcs`: a third
    of a turn, twelve cells, a quarter of a cell rms). With `SeaConfig.littoralDepositionalShare`
    at zero, 7's and 42's are gone, the grading's curvature flow having rounded those headlands;
    99's stays, its cause not isolated. The drawing fits no arc to the census's natural shorelines
    (`CoastLineTest`). 2026-10-09, G2.

<a id="note-2009"></a>

- **About a tenth of the standing water without the ice lies in thin parallel grid-bearing bars
  (rule 13).** `GlaciationTest`'s comb clause measures the ice's own addition, which passes; but
  with the ice off the share of lake cells in parallel bars at a grid bearing is 0.108, 0.078 and
  0.120 on seeds 718106, 42 and 7 at 1024 (notch off, one epoch) on the implicit update, where it
  was 0.014, 0.008 and 0.012 on the capped one. The worlds hold far less standing water (1,676, 7,175
  and 3,892 lake cells against 12,257, 24,088 and 19,488), so in cells it is 181, 560 and 467 against
  172, 193 and 234. Before the uplift was re-derived the ice itself added a comb (5.00% and 3.18% on
  718106 and 7). What makes the bars, and whether they are drainage lines the fill leaves standing
  along grid-bearing valleys, is not diagnosed; a guard on the drainage without the ice is owed.
  2026-09-25, Fix 3b.

  **And a sixth once a lake falls with its outlet.** Fix 3b's review round made a lake's surface
  in the implicit pass fall with its outlet's cut, instead of standing at its filled level for the
  whole pass, so an inflow grades to the lowered water. With the ice off the bars' share rose to
  0.167, 0.168 and 0.153 (561, 1,214 and 642 cells of 3,363, 7,224 and 4,198), and with the ice on
  to 0.159, 0.163 and 0.137. The ice's own share is still no higher than the bare world's, but on
  seed 42 the glaciated world holds 1,554 more lake cells, and the comb clause, which counts cells,
  is over its fiftieth at 2.48%. `StraightRunTest`'s census finds its first ruled bar since the facet
  rule: 27 cells on seed 42 at 512. Both are recorded under the one finding. The likeliest reading,
  not tested: inflows now cut to a lower base, so more grid-bearing channels are deep enough for
  the next round's fill to stand in. 2026-09-25, Fix 3b review round.

<a id="note-2276"></a>

- **Four grid-shaped marks on seed 718106 at 2048, seen while cutting the site's card pictures.**
  Each breaks rule 13; whether the geometry guard's detectors see them has not been checked:
  - the ice caps end in an edge straight down a column, with a fan of rays off it (the ice's work;
    compare the known failure that the sheet's edge runs straight along a row);
  - the dry belt crosses the northern lowlands as a band ruled along a row (the climate's);
  - the estuary sea in the site's styles window has a straight west edge and a straight top (the
    sea level's drowned basins), and shows on the site's Schoolroom card;
  - a short straight double line at the top left of the site's data-view window, in all four cards.
  The site's windows were kept (the three styles and four views must show the same ground), so the
  last two are on the page until the generator is fixed; the site's pictures are all made again
  once the audit's major fixes have merged, and the windows re-picked then if any mark remains.
  2026-09-25, Site 4. Site 5a moved the styles window, and with it the Schoolroom card, off the
  estuary, and put the six steps and the twelve styles in windows that hold none of the four; the
  dry belt also crosses the eastern island along the same rows (about 675 to 700 of the 2048
  sheet). Two remain on the page where the figure cannot move: the band the opening drifts (Site 6,
  now at the sheet's full 4096 by 800 and the page's largest picture) is the author's window all
  the way round the world, so it carries the range's ice cap with its straight edge and the dry
  belt the whole way, and its settled plate shows both; the data-view window's double line is
  unchanged. Site 5b added three figures that cannot avoid them: the lens's whole world and its
  full-size picture carry all four, the data frame (the cards' window widened east) carries the
  double line as the cards do, and the reel's five worlds at 512 show their own ice caps and dry
  belts. Two more marks were seen while picking the relief's patch, the eastern island's western
  end at (2720, 470): a scarp running nearly straight down a column from about (2960, 717) to
  (2950, 820) on the sheet, and a delta flat with straight edges at about (3010-3055, 800-835).
  Both are in the relief, where the tilt makes the scarp plainer; no window of that size on the
  island's range avoids them and the dry belt at once. On the implicit erosion's terrain Site 5c
  looked at every window again and moved four: the styles, the data frame (with the data cards)
  and the relief onto the south-western peninsula, where the comb of gullies down the columns is
  least, and the opening's band off seed 718106 altogether (below); the six steps stayed. What the
  page still shows, because the figure cannot move off it: the lens's whole world carries every
  mark, and the reel's worlds at 512, whole, show small glacier flats of their own.
  **On square cells** (2026-09-29, Q6) the site's world at 2048 rows, 4096 by 2048 square cells,
  puts the south-western peninsula where it was, and every window was kept. The subduction coast
  along its south-east shore is still straight on the diagonal for 687 km at 12 km (690 on the old
  grid), in the styles, the relief and the data frame; the drowned valleys at the top of the
  styles window, the data frame and the six steps are now a lake whose water stands up the gullies
  round it (the lake-area entry below); the northern range's ice cap still ends in straight edges
  on the lens's whole world.

<a id="note-2314"></a>

- **No strip of 800 rows round any world measured is free of long straight runs.** Site 5c traced
  every coast (as drawn, and smoothed to 12 km), shelf break, ice-sheet edge, ice-flat edge and
  land-biome belt edge on the 2048 sheet of 21 worlds (718106, and 1, 3, 7, 8, 12, 21, 42, 64, 99,
  123, 300, 777, 1066, 2024, 2026, 5000, 31337, 65536, 90210 and 424242 made as the application
  makes a world with only a seed, taken to 2048) and flagged every run that stays within 12 km of
  its chord for more than 403 km, the Himalayan front's straightest stretch (Bendick and Bilham
  2001). Every band of 800 rows on every world holds at least one; the fewest on a band with 40%
  land or more is three. On 718106 the land-rich bands carry 22 or more, among them the ice cap's
  flats and the subduction coast straight down a column (the trench-is-a-plane entry). The page's
  band is now seed 1's rows 848 to 1,648 from column 3,264, the maintainer's choice of three
  offered; it keeps two coast runs, the smoothed coast from about (735, 1007) to (819, 1126) on the
  sheet, 427 km, and the shelf break from about (2139, 1530) to (2295, 1572), 473 km, and one belt
  edge of 434 km along a row near 1,375; its range's flanks also show the comb of gullies down
  the columns, plainest of the three offered. The full picture refresh after the square grid picks the
  band again, by the same measure. 2026-09-26, Site 5c.
  **On square cells** (2026-09-29, Q6) seed 1 at 2048 rows makes the same country, and the
  maintainer kept the window, from three offered. The same rows now hold five runs past the bar,
  all within 61 km of it: the smoothed coast of 464 km at about (3080-3238, 1117-1130) and four
  shelf breaks of 410 to 426 km, and one belt edge of 460 km. Three marks the rows cannot avoid
  without losing the range: its small ice cap drawn gray and smooth with a straight top edge along
  a row for about 200 km at about (269-479, 1043-1105), in the band and the link preview; a second
  scarp straight on the diagonal at about (800-930, 1200-1390), in the band; and the lighter lake's
  shore standing up the gullies round it at about (4380-4480, 1310-1360), in the preview (the
  lake-area entry below). The measure, ported to square cells, reads the comb either way.

<a id="note-2428"></a>

- **Chunk 4a's climate moved the drawn ice's straight runs at 2048, recorded for the ice chunks.**
  The drawn ice follows the climate, so solving the gyres moved `ICE_EDGE_ALONG_A_ROW`'s marks in
  the 2048 census (`GeometryExpectations.at2048`), base 3a66025 against 4a's head: seed 42's
  facets clean against 199.0 cell widths; 969495's clean against two runs, 215.0; 1234's 179.3
  against 188.6; 718106's 273.0 at (1030, 1761) against two runs, 189.0 at (998, 1784); 99's
  row-bearing preference clean against 1.647; and 59758's cleared, 1.555 against clean. They go
  to the ice chunks, which will change what the map draws as ice: the maintainer has chosen that
  the drawn ice follows the sheet's thickness, which retakes every one of these. 2026-09-26, 4a.

<a id="note-2436"></a>

- **Peoples' borders follow circular arcs on 59758 at 2048.** Two arcs of about 123 degrees on
  circles 10 to 12 cells across, `PEOPLES_BORDER_ARC`, a finding first made by 4a's census: base
  3a66025 clean, 4a's head two. The peoples settle by habitability, which the solved currents
  moved, so this is 4a's climate reaching a rule of the peoples' that draws a round edge where
  its inputs allow one. 2026-09-26, 4a.

<a id="note-2441"></a>

- **A realm border follows a circular arc on 59758 at 2048.** One arc of 127 degrees on a circle
  11 cells across, 0.22 cells rms, `REALM_BORDER_ARC`: base 3a66025 clean, 4a's head 127.5.
  Realms follow habitability too, so this is 4a's climate moving a border onto a round path, as
  with the peoples' arcs above. 2026-09-26, 4a.

<a id="note-2623"></a>

- **A lake fan outlives its lake, and what it leaves is a sill.** On 718106 at 2048 the deposited world holds 23,362 cells of standing water (graded) and 24,421 (ungraded) against 20,998 with no deposition at all, and the window where deposition ponds the most - `[48,400,203,650]`, found by `BayHeadDeltaAuditTest` - holds one lake of 1,038 cells the no-deposition world does not have. `DepositionLog` says its shore is ringed with lake-fan spoil, and a render of the log's mechanism over the window (looked at during T4, not kept) shows that spoil lying in a ring well outside the present shore. The reading of that picture, which is an inference and not a measurement: the rounds ponded a far larger basin there, fans were built into it, the basin's rim was cut and it drained, and the spoil laid across its floor was left standing across the hollow in the middle. A fan is stopped two pond depths short of the surface it is built toward (`HydraulicErosion`, the lake inflow branch) so that every cell it touches is still water afterwards, and that is true of the surface it was built toward and not of the one the basin drains to later; sediment sits in its own array until `settle` adds it to the terrain at the end, so the per-round breaches lower the rock under it and not it. Nothing forbids cutting it afterwards: the closing breach is blind to mechanism and `openMouths` cuts any spoil under a drawn course, so what preserved these lakes is one of their limits - the closing breach's stream power, floor and reach, or `openMouths`' discharge threshold, which a small basin's outflow does not meet - and which one is not yet measured. The graded rule has no say in any of it, which is why the two settings hold nearly the same water in that window (3,699 and 3,687); over the whole world they make fourteen and thirteen lakes the no-deposition world lacks, 5,600 and 6,100 cells, and the audit case prints, for each, the gross deposition on its shore by mechanism. The audit's water clause is therefore printed as a census and not asserted. What would answer it: find which limit preserved the lakes (a round-by-round trace of one basin's spill and floor), then either stop a fan short of the floor of the basin's outlet rather than of its surface or give the closing breach a drained basin's former discharge, and measure whole-world standing water against the no-deposition world on both authored seeds at 1024 and 2048. With it, a discriminating guard for the graded rule itself, which no per-merge test has: a controlled channel whose upstream margin leaves the ungraded rule headroom to deposit and the graded rule none, shown failing by forcing the graded branch to a zero grade. Whole-world standing water on deposited worlds has stood at or above the no-deposition figure since E6 (1.04x and 1.16x at 1024 then; 1.26x and 0.99x at 1024 and 1.11x and 1.16x at 2048 on the 3.2 tree), so this is not new, only named. 2026-09-22.

<a id="note-2846"></a>

- **A shore is still a cell over the bar, and nobody has looked at it.** On the merged tree — S2b's
  flood repair included — `StraightRunTest`'s `report how straight every shore is` finds one body of
  standing water on six worlds outside the bar it derives: a 296-cell lake at (1075,1998) of 364673
  at 2048, with a 20-cell run due north-south against 18.7 allowed, **1.07 times the bar**. Every
  other measurable body on those worlds is at 0.93 times or under. That is marginal where F30's own
  two were 1.20 and 1.75, and it is a different body from either, so nothing in F30's diagnosis
  applies to it without being re-done. Whoever opens it should find out what cut it before deciding
  anything: if it is the same family the case can go back to being the assertion it was written as,
  and if a lake of three hundred cells can honestly carry a 20-cell straight edge then the bar's
  `STRAIGHTEST_SHORE_OVER_A_CIRCLE` wants re-deriving against Earth's straightest *small* lake rather
  than against Tanganyika. 2026-09-14, F30.

<a id="note-2969"></a>

- **The straight rivers and ruled lake shores on 364673 are not the ice at all.** The author
  reported three things in the window at (1560,1480)-(2048,1968) and only one of them was glacial.
  The lakes at about (1740,1760) and (1715,1825), whose shores run straight at 45 degrees, and the
  dead-straight north-south river at x = 1788 between y = 1717 and 1770, are *identical* with
  `GlaciationConfig.enabled` false: zero cells of water differ in a 61-cell box around either lake
  and every flow target along that river is the same with the ice off. So whatever rules those
  shores is upstream of this stage — the terrain the belt is built from, the depression fill, or the
  routing — and it is still there. The straight ridge the upper lake's north-east shore lies against
  is the thing to look at first. 2026-09-14, I2.

<a id="note-3103"></a>

- **A below-sea-level basin can come out four rows deep and twenty-five columns long, and nobody
  has looked at one.** S2b's repair to `fillDepressions` reaches, for the first time, land that the
  enclosed-water rule left standing below the water beside it, so those hollows now hold standing
  water instead of lying dry and undrained. On seed 7 at 512 one of them is 28 cells at (344,477),
  590 km by 47 km on the ground and within 1.12 cells of one straight line — straight enough that
  `StraightRunTest`'s ruled-bar census counted it until that case was split by the sea-level cut.
  It is not the ruled *trench* the census exists to catch: it sits at 0.272 of the field against a
  shoreline at 0.632, its floor is not flat, and the world built with the plain routing rule has no
  such basin at all. But an inland sea that shape is a claim about the map, and the only thing that
  can judge it is a render of the seed it is on, which nobody has taken. 2026-09-14, S2b.

<a id="note-3322"></a>

- **At 256 rows a rift's anchor can sit two cells off.** `anchoredCourse` anchors a course at the
  first cell whose bisector coordinate reaches zero; on seed 59758's rifts 1-13 and 3-10 the 256-row
  course reads 54 and 41 km further along than the 1,024-row one at the same ground (the median over
  cells matched within a cell), where every rift at 512 rows is within 17 km. `RiftIdentityTest`'s
  share passes, leaving each stretch's end half-grabens out as its text allows. What would settle it
  is an anchor fitted over the course rather than read at one crossing. 2026-09-30, L1's review
  round.

<a id="note-3329"></a>

- **Seed 5's ocean does not solve with the pressure departure off.** `OceanCirculation` stops at a
  relative residual of 0.0017 to 0.0019 after its 200 iterations against a tolerance of 0.001, at 256
  and 512 rows, with `climate.pressureWinds` false (the setting `MeridionalWindTest` builds its
  worlds with), and solves with it on; the tree before L1 fails the same way, so L1 did not cause it.
  Found by L1's monsoon scan, which skipped the seed. 2026-09-29, L1.

<a id="note-3334"></a>

- **A world of square cells carries more ice at 60 to 90 degrees than a change of grid gives.**
  `GridShapeTest` compares the same seed at 512 by 512 and at `forRows(512)`, band by band. Its
  ice clause runs as a known failure. Seed 1234 at -75 to -90 degrees carries +0.017 of the band as
  ice. Seed 99 carries +0.022 at 75 to 60 degrees and +0.022 at -60 to -75. 512 by 512 against
  1,024 by 1,024 moves no band more than 0.016. The deserts, the land's rain and the warmth hold.
  Glaciation's cell-space operators reach twice as far north-south on square cells: the relief
  window, the discs and the square windows. They are the first suspects, and Q2 re-measures them.
  2026-09-28, Q1.

  **Q2 re-measured it** with the coast's reach in kilometers (234 km on square cells too, where it
  was 117): seed 99 at 75 to 60 degrees moved to +0.021, the other two figures held. The
  glaciation's cell-space operators were not isolated. 2026-09-28, Q2.

<a id="note-3346"></a>

- **Square cells tip four clauses the 512 by 512 grid passed, three running as known failures, none
  of them isolated (Q2).** The ocean is still solved on its own grid of cells twice as wide as tall,
  which is the switch's next chunk, and is the first suspect for the first two.
  - `ColdWaterPlacementTest`: seed 42's coldest northern eastern-boundary water, -2.22 C, lies at
    7.9 degrees, in the equatorial tongue, where on the 512 by 512 grid it lay at 26.5.
  - `PressureWindTest`: the cold half blows onto the subtropical continents' equatorward and eastern
    coasts at +0.31 m/s pooled, where it blew off them at -0.17; seeds 42, 1234 and 99 onshore.
  - `SeaLevelHistoryTest`: the lowstand's pooled gain in estuary mouths is 1.47 against the 1.5 read
    off the 512 by 512 grid's worlds (1.60 there); every seed still gains.
  - `IceSheetTest`: no audited sheet fills a third of its dome's 500 km disc; the sheets near their
    domes cover about a third less ground than on the 512 by 512 grid. The flow clause reads seed 20
    instead, scanned for a dome that qualifies, so it is not blind; the audited seeds' shrinking
    domes are the finding left.
  2026-09-28, Q2.

<a id="note-3422"></a>

- **`OutletResolutionTest`'s resolution contract has two hundredths of room left.** Seed 59758's
  standing water spreads 1.39x across 512, 1024 and 2048 against a bar of 1.4; with F17's
  drowned-valley fill off it reads 1.37x, and the test's own comment records 1.14x when the contract
  was written, so the drift is mostly older than this chunk. A sub-grid correction necessarily does
  more at a coarse grid — that is what sub-grid means — so anything else of this kind will push the
  same figure. The term that actually misbehaves is a 755-cell drowned basin seed 59758 has at 1024
  and not at 2048, which nothing in F17 touches. 2026-09-13.

<a id="note-3457"></a>

- **The drainage's standing water grows with the grid, and nothing guards it where it belongs.**
  `GlaciationTest`'s resolution clause used to assert that the lake share of land grows by less than
  2.0 when the grid doubles, on seed 42, through a glacial mask. F22 stopped asserting it, because
  the same quantity measured across seeds does not hold still: standing water above the sea-level
  cut, as a share of land, grows by 2.29 on seed 42 between 512 and 1024, 2.32 on 7, 6.80 on 1234
  and 0.41 on 99. One seed cannot carry a bar on a figure with a sixteen-fold spread. The clause it
  replaced still catches the mesh it was written for by shape — trough depth, till, the comb, the
  filaments — but the whole-map question it was also being asked, whether the drainage selects lakes
  per cell or per unit of map, now has no guard at all. It belongs in `ResolutionScalingTest`,
  pooled over several seeds rather than read off one. 2026-09-13.

<a id="note-3467"></a>

- **The facet routing doubles the share of standing water lying in thin parallel bars, and no
  guard owns that figure.** On seed 42 at 1024, with the outlet notch and the tectonic history off
  and the ice switched off as well, the share of lake cells in a thin grid-bearing bar with a
  parallel twin within ten cells goes from 3.00% (49 cells of 1650) under the old steepest-of-eight
  rule to 6.03% (124 of 2060) under the facet rule. The other two seeds the comb case uses barely
  move: 718106 reads 1.21% and 7 reads 1.65%. This is the opposite direction from what the routing
  change is for, and it is not the ruled *bar* F18 removed — `StraightRunTest`'s census of
  twenty-cell straight bodies is 0 on every seed — but short bars of four cells or more, running in
  ranks. A plausible mechanism is that drawing the receiver across a facet makes neighbouring flow
  lines converge and diverge where the plain rule ran them all the same way, which puts more short
  reaches side by side; that is a guess and has not been measured. `GlaciationTest`'s comb clause
  used to be where this figure was asserted, and it has been restated to measure what the ice adds
  because the ice adds none of it (-3 cells on seed 42). The drainage's own parallel-bar share now
  has no guard. It belongs beside `StraightRunTest`, over several seeds, with the routing rule as
  its control. 2026-09-13.

<a id="note-4038"></a>

- **A drowned basin opens to the sea through a strait one cell wide and hundreds of kilometers
  long.** On seed 1 at 2048, in the site's opening band (sheet window 3264, 848, 1600 by 800, which
  crosses the east-west seam), a channel of sea one cell wide runs from an inland arm of the sea
  west along the southern foot of the east-west range to the coast: roughly 670 pixels of the
  4096-pixel sheet, about 2,000 km at 2.9 km a pixel, measured by eye from the band, around rows
  1,340 to 1,420. `SeaLevelStage.drainDrownedBasins` makes it: a basin whose floor stands below the
  waterline has its outlet notch cut down to the waterline, so the basin joins the ocean at the next
  labeling and the map shows "an arm of the sea with a narrow mouth". The notch is as wide as the
  river's one-cell course, so the mouth is one cell wide for the whole length of the river that cut
  it. It runs where it does because the collision belt's foot is a straight valley the length of
  the belt (the entry above). Water colors (2026-09-27) stopped the coast being inked shut over
  it, so it now draws as a thin line of water instead of a black one, but the feature itself has no
  Earth analogue: drowned valleys (rias, fjords, the Chesapeake's arms) are the valley's own width
  flooded, and sea straits such as the Bosporus are short. A sill taken below the waterline should
  let the sea into the valley floor across its width below that level, and a basin whose outlet
  cannot be taken below the waterline should stay a lake, or a dry depression, as the Caspian, the
  Dead Sea and the Qattara do. Wants measuring (the channel's length, width and count across the
  standard worlds) and a rule for how wide a drowned outlet opens. The ruled belts' repair may
  remove this one; others may remain. 2026-09-27, seen by the maintainer on the live site.

<a id="note-4089"></a>

- **Saw-tooth lake shores and forty-five degree bars.** Thin one- and two-cell bars of water along
  the flow grid fringe the lakes in 718106's southern rift at 2048: 107 cells in the author's
  window, of which 102 are there with deposition switched off entirely, so they are the depression
  fill's or the routing's rather than the spoil's. Not yet traced further. 2026-09-12.

<a id="note-4222"></a>

- **The ice makes almost no lakes any more, because it cuts almost no valleys.** `GlaciationTest`'s
  two glacial-lake clauses are findings from W1 rather than assertions. Pooled over seeds 42, 7 and
  718106 at 1024 — pooled because two lakes against one on one seed is not a density — the ice
  raises cold-country lake density from 0.21 to 0.28 per 10k cells, where the clause asks for three
  times, and the iced zone ratio reaches 1.70 against a bar of 2.5. The budget line says why:
  `trunks=0 cirques=0 moraines=0` on seed 42 at 1024, with 31,453 cells channelled and *nothing
  refused*, so no flow path is even proposed as a trough. The candidate test asks that a path carry
  `minCatchment` of the whole frozen area's ice, and W1's energy balance replaced a few
  concentrated mountain ice fields with one diffuse 41,000-cell sheet, under which no single valley
  can clear that share. The climate itself is not the complaint — the pooled permanent-ice share is
  8.7% of land against Earth's 10.1% — so the repair is `GlaciationStage`'s catchment thresholds
  re-derived against a mask of that shape, with the comb and lattice clauses (which still pass)
  protecting the D8 artefacts while it is done. 2026-09-13, W1.

<a id="note-4235"></a>

- **A drowned basin is over the Caspian cap again, and the cap is the thing to look at.**
  `OutletResolutionTest`'s clause on basins below the sea-level cut was an assertion from H5b and is
  a printed finding again from W1: seed 42's largest walled-off hollow at 2048 went from 3,453 cells
  to 4,924 — 0.86 times the Caspian's share of its land to 1.23 — because the glacial mask is now
  struck on a colder world's own rainfall and the ice carved somewhere slightly different. Nothing
  about the outlet notch moved and the post-cut pass is not short of passes. The clause could only
  ever discriminate while the two sample hollows sat under an Earth figure, and that figure's
  meaning on a world a seventh of Earth's size is the open question two entries below this one:
  1.23 times the Caspian's *share* of a world this size is a fifth of the Caspian's actual area.
  Whoever settles the cap should settle this clause with it. The largest lake in the land is still
  asserted against the same figure and is well under it, at 0.16%. The same case's "at least one
  seed still forms a ratio" clause is a finding now too, and for a plainer reason: it was passing on
  seed 59758 reading 0.501% standing water against a floor of 0.500%, and W1's climate moved it to
  0.371% while moving seed 42's the other way, 0.120% to 0.210%. The spread that floor protected was
  retired by S1 in favour of `ScaleFreeTest`, so what it guarded is already measured elsewhere.

## Test infrastructure and resources

<a id="note-886"></a>

- **`EarthSizeGeometryReport` runs out of its 2 GB heap in the drawing's deep tier.** Twice on
  RM1's branch, in `:cartography:deepTest -Pstages=rivers` run beside `:worldgen:deepTest` and
  `:desktop:deepTest`, generating an Earth-sized world (`OutOfMemoryError` in
  `BoundaryLayer.convergenceOmegaPaPerSecond` under the erosion's provisional weather); alone, on
  the same tree, it passes in nine minutes. Not traced to RM1, whose change is in the rivers stage
  after the climate; the module's per-merge heap (`cartographyTestHeap`, 2 GB) may simply be short
  of a coupled climate at Earth's size. 2026-10-13, RM1.

<a id="note-1185"></a>

- **The two layers' march and the deep tiers' heaps (W2e, W2f).** W2e's march cost twice W2d's
  climate (a world 129 s against 80, its four climate runs 91 s in 64 laps against 38 s in 38) and
  held half a gigabyte more at 1,024 rows. W2f brings it to a world of 87 s and climate runs of
  49.6 s in 46 laps, a lap's march 657 ms (W2d: 540) beside an atmosphere of 252 ms a lap, and the
  climate's live heap over the world from 2.26 GB to 1.69 on seed 42 (W2d: 1.46); the ledger row
  W2f has the measures. What W2f did not bring back: the 46 laps against 38 (the entry "The march
  settles in more laps than W2d's"); the lap's march itself, which at 657 ms is bound by the machine's cores (the row pieces' scaling
  flattens from 680 ms in eight to 650 in twelve and 676 in sixteen); and the heaps. The deep worldgen tier's four 3.5 GB workers lose five tests in three classes to the heap (`GlacialBasinShapeTest`, `RealmIdRangeTest`, `StraightRunTest`; W2e: nine in six classes) and, at 4 GB each, two in two (`RealmIdRangeTest`, `StraightRunTest`), every one of which passes alone at 3.5 GB: a worker that has run other classes keeps their worlds, 0.37 to 0.48 GB live for each of 1,024 rows, beside the climate's 1.69 GB over its world, so what it needs is more than 4 GB (not measured above that: four workers over 4 GB do not fit the machine's free memory beside the rest of the tier). The deep desktop tier's 3 GB worker runs out of heap in `WorldLinkDesktopTest`, which passes alone; at 4 GB the whole tier of 24 tests passes. The deep drawing tier's `EarthSizeGeometryReport`, which W2e could not run in its 2 GB heap even alone, passes. The remedies still
  open, in order of reach: the banks (five double arrays a season; since PF a bank holds only what a
  turn or the mean wind left in a row of the other sweep, so they could be kept for those cells alone;
  not tried); the graphics path, whose kernel form the arithmetic keeps; or the budget itself, which
  is the maintainer's. 2026-10-17, W2e; 2026-10-18, W2f.

<a id="note-1657"></a>

- **`GroundFiguresTest` fails on main at 4c7f3a4a.** Its case *no figure in the source is counted
  in cycles round the map or as a share of it* names `Shoreline.kt:179` (`:cartography`, G2's
  drawn coast), `width / PIECES_PER_SIGMA`, as dividing the grid. Seen on both everyday runs of
  `:worldgen:jvmTest` in WC1, which changed no generator or drawing code; whether the figure is a
  length on the ground the scan misreads or one in cells is not checked. 2026-10-10, WC1.

<a id="note-2541"></a>

- **`EarthSizeGeometryReport` is at the edge of the cartography deep worker's heap (W2g).** In `:cartography:deepTest -Pstages=climate` it ran out of its 2 GB heap behind the tier's other three classes, on a tree whose processor path is W2f's to the bit; alone it passes in 11 min 33 s, as at W2f. Its worker's heap, or its order, wants a look before the next chunk that moves the climate. 2026-10-18, W2g.

<a id="note-2624"></a>

- **The audit tier cannot be finished on the machine T3 ran it on, and the fault is the machine.**
  Three `EXCEPTION_ACCESS_VIOLATION`s inside `jvm.dll` in one day, 2026-09-21, in three processes
  doing three unrelated jobs. The first killed the test worker 180 seconds into the tier, on the
  exception-throw path under `LandmarkStage.generate`'s `sortByDescending` — which reads as a
  comparator raising Tim sort's broken-contract error, and `NationStage.habitability` does end in
  `coerceIn(0f, 1f)`, which passes a not-a-number straight through because every comparison against
  one is false. It is not that: the same class was rerun on the same commit with the same three
  worlds and went through the generation, failing only on the assertion it was already failing on.
  The second took out the build daemon's **C2 compiler thread** while it was compiling Kotlin,
  which shares nothing with the generator. The third, at the byte-for-byte same address as the
  first (`jvm.dll+0x820c2a`), killed the worker again after `ScaleFreeAuditTest`, so the five
  classes after it alphabetically — the snow balance, the stage profile, the straight-run network,
  the tectonic history and W1's renders — never ran at all and reported nothing.
  In the same run three classes threw index errors from three different stages with values no
  program produces: `PlateStage.classifyBoundaries` read plate 2,055 out of fourteen,
  `SeaLevelStage.markUnreachableWaterAsLand` cell 2,048 out of 790, and `FlowRouting.drainageOrder`
  went exactly one past the end of a 1,593,836-cell array. A plate id of 2,055 among fourteen
  plates is not arithmetic going wrong, it is a word of memory that changed; and the same machine
  is faulting in the optimiser. Treated as one fault with one cause.
  Recorded rather than fixed, and recorded rather than dropped, for three reasons: a tier that
  dies at a class reports every later class as never having run, which is most of what
  "chronically red with a rotating cast" looks like from outside; the reds that are real are
  invisible underneath it; and a machine whose virtual machine faults in the optimiser can also
  finish a run with numbers that are quietly wrong, so a figure measured there alone is worth less
  than one a second machine has seen. **Nothing in this chunk's ledger row that was measured only
  on that machine should be treated as settled until the nightly runner has agreed with it.** If
  any of the three index errors ever reproduces on the runner, the habitability path above is
  where to start on the first of them. 2026-09-21, T3.

<a id="note-3378"></a>

- **The per-merge tier is as long as the worker that draws `GlaciationTest`.** Gradle deals the
  classes to its four workers without looking at what they cost. At Q2b the worker that drew
  `GlaciationTest` ran from the tier's first minute to its last, the 52.9th, 43.0 minutes of it
  in the classes whose shared worlds name it, while another had finished every such class of its
  own by the 14th. `GlaciationTest` alone is 21.6 minutes, fourteen worlds of 1,024 rows, and
  `ScaleFreeTest` (6 minutes) and `DeltaMouthTest` (5) drew the same worker. The classes add up to
  138 minutes, 34.5 a worker. Done at Q2b: `GlaciationTest`'s three cases are three classes
  (`GlaciationTest`, `GlaciationLatticeTest`, `GlaciationCombTest`, 9.4, 4.9 and 8.6 minutes run
  side by side), and `IncrementalReuseTest`'s equality and identity cases run at 128 rows (the
  class 4.8 minutes from 7.9). Not measured on a whole tier yet. Left: a store the workers
  share, so that the 1,024-row worlds, 21 distinct worlds made 30 times, are made once a tier.
  2026-09-28, Q2b.
