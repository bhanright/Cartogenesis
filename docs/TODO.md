# To do

- **The margins' sediment fills a deep gulf as one round shelf lobe (CP2's fix round, traced, not
  fixed).** On the site's world (718106, the site's settings) the gulf between the two northern
  landmasses, 4,000 to 5,900 m deep in the plate stage and the erosion stage, is laid by
  `SedimentFill` (`SeaLevelStage.layAndCut`) as one platform at the shelf's depth, 131 to 132 m,
  over some 4,000 km at both 512 and 1,024 rows, and the platform's seaward front is a near-circle on
  the ground (from the render at 512 rows: center column 493.6, row 80, radius 15.6 cells). The
  glaciation stage moves its water by at most 61 m and stands no ice on it; with the ice off the lobe
  is the same. The geometry census does not see it: its arc detector finds no arc there at 512 or at 1,024
  rows on either tree (the rim's best circle is out by 0.9 to 1.4 cells against the detector's
  quarter cell), so no guard of its shape is committed. The lobe's fix waits for the owner's word. 2026-11-07, CP2.
- **Seed 9's seaways are the history's young rifts, uncovered by the floor's removal (CP2's fix
  round, traced, for the rift and fill chunks).** The seaways across seed 9's northern landmass lie on
  the crust's rift mask (rifted 5 Myr ago, the crust thinned to 11 to 34 km, its Airy datum 0.3 to
  3.0 km under the cut's and its stretched heat 0.4 to 1.8 km). The trough is water on the head's
  stage and on CP2's alike; what changed is the ground beside it: the regional floor stood that
  country 500 to 1,000 m higher (the base relief 455 to 1,078 m along the transect with the floor,
  75 to 390 m without), and its shoulders were land. The stage's land in one piece reads 0.907 with
  the floor (the head) and 0.901 with the floor and CP2's split, 0.696 on CP2 and 0.615 with the one
  figure and no floor: the floor, not the split. Whether a young rift should stand open as a seaway
  this long, and whether the fill should close it, is the rift and fill chunks'. 2026-11-07, CP2.
- **The craton's bands and the texture are scaled by deviations that weigh every cell alike (the
  ground windows' chunk).** `CratonRelief.toUnitDeviation` and `PlateStage`'s `deviationOf` divide
  a band by its deviation over the map's cells, each cell counted alike; on the ground a deviation
  is area-weighted, each cell by the cosine of its latitude (docs/CONVENTIONS.md, rule 14), so the
  polar rows' slivers count as the equator's cells. Left as it is in CP2's fix round, which moved
  only the long band's window. 2026-11-07, CP2.
- **The disc mean has a seam and no card (CP2's fix round, offered).** `GroundDiscMean`, the disc on
  the ground that parts the craton's relief, is offered to the crust's card through
  `CrustMapAccelerator.groundDiscMean` as the plate stage's per-cell passes are, and no device takes
  it: it is a window, not a cell's own arithmetic, and the processor's pass costs `K` rows a cell
  (55 at 1,024 rows). A card twin, held to the processor's answer by a parity fixture as the others
  are, is the ground windows' chunk's to build with the other windows it moves onto the disc.
  2026-11-07, CP2.
- **The margin's 700 m and the ocean floor's 250 m were read with the floor in the spectrum (CP2's
  fix round, open).** Both deviations were set when the base relief
  carried its regional floor; with the floor gone (CP2) they stand on a narrower band, and the land's
  mean fell with it (`HypsometryTest`, recorded). The lawful answer is to re-read both on Earth in the
  band they now carry, by `ShieldBands`' windows and disc means: Earth's margins within 400 km of the
  2,000 m isobath for the 700 m, and the ocean floor for the 250 m. The margin's field carries no bias over the ring (its mean there within 9 m of nothing on the standard four), so this is a question of the band and not of the rims' height. Not built. 2026-11-07, CP2.
- **The continents' rims stand too high to take the drowned crust (CP2, measured).** With the
  craton's relief Earth's in both bands and no regional floor, the sixty worlds' interiors still
  hold more of the drowned crust than Earth's (median 0.466 by composition and 0.495 by elevation,
  48 and 54 of the 60 over Earth's 0.291; `ContinentalConfigurationEnsembleTest`'s drowning clause,
  failing). The ring, the crust within 300 km of its edge, is Earth's share of the crust (0.301
  against 0.292) but drowns 0.44 of itself against Earth's 0.681; the interior crust drowns 0.19
  against 0.116. On the standard four the ring platform (under 2 km, above -500 m) stands 531 to
  890 m over the 29% cut where Earth's stands at 146 m, the interior platform 396 to 857 m where
  Earth's stands at 458: the rims, not the interiors, are what differ. The ring's hot back-arcs
  (the history's heated share of the continents 0.395 pooled on CA1's worlds against Earth's mobile
  belts' quarter, recorded failing in `TectonicHistoryTest`), the margin's 700 m of relief and the belts at active margins are the candidates; none is
  traced. The brief named the plate stage's fill of open sags as the next chunk if the drowning
  held with Earth-like relief; the levels say the fill would answer the interiors' sags but not the
  rims. 2026-10-31, CP2.
- **CP2's worlds carry about half Earth's long band in their shields, size for size (CP2's second
  round, measured; the clause prints).** `ShieldReliefTest` now admits a craton interior by its
  state (the old belts', thermal and present belts' terms under 50 m together,
  `CratonInteriorTerms`) and reads Earth's boxes and the worlds' interiors alike in windows of
  Earth's nine boxes' extents and a square of the flexural wavelength, each size placed alone with
  up to 16 percent of a window in holes (`ShieldBands`). Size for size against Earth's windows of
  the same extent, at the plate stage, CA1's head reads 0.86 to 1.19 times Earth's long band, every
  size compared inside Earth's, and CP2 0.34 to 0.66 times it, under Earth's at the West African
  craton's and Yilgarn-Pilbara's sizes (55 and 59 m against 63 to 257 and 60 to 228); the one figure
  alone reads as CP2 does and the sixty ensemble worlds agree (61 and 52 m pooled at those two
  sizes, 0.36 to 0.60 of Earth's long band at the six sizes compared). On the history CA1b and BR1
  left, merged into CP2, the worlds before CP2 read inside Earth's at every size compared and CP2
  under it at Yilgarn-Pilbara's size alone (53 m against 60 to 228), the West African craton's now
  inside (68 m). The clause would be armed only if it failed on the world before CP2, and it does
  not, so it prints. Two asymmetries lean toward Earth reading rougher and are not parted here: the
  admission (Earth's boxes are admitted by elevation, distance from the 2,000 m isobath and box
  alone, so Earth keeps its superswell, roots and heat, Kalahari-Congo and the Canadian Shield
  carrying most of its long band, where the worlds' are taken out), and the two surfaces (Earth is
  read at its finished surface, the worlds at their plate stage). At the finished ground CP2 reads
  40 to 122 m and the head 46 to 144 against Earth's 47 to 160 at the sizes compared: CP2's finished
  ground carries 1.3 to 2.2 times its stage's long band, likely the drowned interiors' fill.
  **Re-read the long band at the finished ground after the drowned-interior chunks, BH1 and then the
  cratons' depletion**, before any amplitude is moved. 2026-11-07, CP2.
- **Earth's two largest boxes hold no window of their own extent (CP2's second round, instrument).**
  Under strict containment the Canadian Shield's box spans 45 rows of cells against its window's 46
  and Kalahari-Congo's 42 columns against 43 (the Russian Platform's misses by a row and a column too),
  so `ShieldReliefTest` prints those two sizes for the worlds alone, where the state interiors hold 6
  and 12 such windows on the standard four. A box's own window taken as its cells would add one
  window each, not a population, and was not taken. Re-read if the boxes are redrawn on the ground
  rather than in degrees. 2026-11-07, CP2.
- **CP2's ground brings three new violations into the 2,048 census on the site's world (CP2's
  second round, attributed on CA1's head, not re-recorded).** `GeometryGuardAuditTest`'s census at
  2,048 columns, the site's world alone, on cb7c9713 and on f3016e46: the biome edges run straight
  along the equator's row for 69.0 steps at (974,510) against the bar of 62.7, where CA1's head's
  longest such run is 42.0 at (915,510) (the edge the biomes draw across the equator's row is older
  than CP2; CP2's ground lengthens it past the bar); the isobaths crease in 11 places, the worst
  12.09 at (1286,85) against 6.30, and run a facet of 54.9 cell widths at (1935,996) against 52.5,
  where the head's are clean (3.38 and 49.2); and the ice sheet's edge draws one arc of 181 degrees
  and 15.5 cells' radius at (893,866), where the head's draws none. The two the fix round named on
  f518e34d: its terrain contours' crease (6.351 at (135,710)) is gone on f3016e46, and the head has
  its own (6.574 at (737,531), CA1's or older); its biome edge is the first above. The census draws
  each violation's place as it runs (`CensusImages`). To be decided before the record moves; read
  on CA1's history, the merged tree's census at 2,048 is the next entry's. 2026-11-07, CP2.
- **The merged tree's re-record stopped short of eight clauses (CP2's second round, after CA1b and
  BR1; not recorded).** With the TH1 line at 85971ab0 merged into CP2 and the records re-taken,
  these fail on the merged tree and were left failing, each to be decided before its record moves,
  none attributed between CP2 and the history it now stands on: the census at 512 finds a new
  violation, seed 99's biome edges running along the equator's row (row 256) for 71.0 steps at
  (630,256) and again at (422,256) against the bar of 61.1, the same edge the census at 2,048 finds
  on the site's world (above); `HypsometryTest`'s control no longer fails, the shelf clause passing
  on the platform before H1 (0.216 of the land's area inside Earth's 0.250 +- 0.057), so it proves
  nothing; `CombGuardTest`'s half-height control no longer sees its comb down the columns (seed 7
  0.09 down a column and 0.09 along a row, seed 42 0.19 and 0.29), and the flanks' recorded comb
  turns from the columns to the rows (seed 7 0.28 down a column to 0.26 along a row, seed 42 0.18 to
  0.51 along a row), a comb along the grid's rows that rule 13 does not let a record hold;
  `FilledPlainCourseTest`'s polar rivers run in ruled lines past the record (60 to 75 degrees 1.5609
  a thousand km against 1.5460, 75 to 90 degrees 2.1014 against 1.2370); `SatelliteStyleTest`'s
  colder summers open the rock on 1,222 cells but leave them too green (green less red 2.1, then
  -6.0, where the clause asks a fall of more than 10); its corridor footprint clause finds nothing
  to compare on either world (seeds 969495 and 42, each read alone: the zero mask is the recorded
  one and the square root's, but no channel cell's river is as wide as its cell and the wettest
  within the kernel's reach), a step last reached at LT1e-1, since the style's records went stale
  with CA1 and the TH1 line's head still carries LT1e-1's, so when the wide channels went is not
  known; `RoutingCensusTest` finds records the pin did not carry (seed 1234's lakes crease once,
  10.28 at (1428,1015), and their open water 10.29 there; seed 59758's coast creases twice, 7.006 at
  (474,976) and at (1963,981)); and the census at 2,048 meets four layers and detectors with no
  finding named (seed 42's outlet troughs, RECTANGLE; its floodplain deposits, ISOTROPY and CREASES;
  seed 1234's lakes' open water, CREASES), so its record, stale since before CA1, stays as it was.
  2026-11-07, CP2.
- **`CratonInteriorTerms` copies the plate stage's stamping steps (CP2's second round, test
  support).** The stage hands out neither its stamped uplift, before and after the hotspots' cones,
  nor its belt fields, and that round could not change the stage, so the guard's support reaches the
  private steps by reflection and copies their arithmetic, held to the stage on every world it reads
  (the rate of rock uplift and the nearest boundary class must match on every cell, or it throws).
  A reading of those fields from `PlateStage` itself, for the tests, would retire the copy. 2026-11-07, CP2.
- **The land stands lower since CP2 (measured).** The craton's swells went with its sags: the land's
  mean 640 to 595 m against Earth's 840 +- 224, the 500 m to 1 km band 0.174 to 0.143 of the land
  against 0.196 +- 0.029, under 500 m 0.591 to 0.636 (`HypsometryTest`, the standard four at 512
  rows, two clauses failing). The one figure carried the epeirogenic swells, the Brazilian and
  East African highlands at 1,000 to 1,700 m, which nothing else in the model makes; a field of
  dynamic topography with its own fill, held to the long band's 97 m inside a craton after the
  fill, is the place for them. 2026-10-31, CP2. Attributed in the fix round, on the standard four in
  the four settings the floor and the split make: as settings' effects, the floor held the mean up
  by 28 m and the band by 0.017, CP2's split took 17 m and 0.013 off them, and the two interact by
  12 m and 0.006; place by place, the fall from the head to CP2 (45 m) is 36 m in the crust beyond
  300 km of its edge and 9 m on the ring within it. Recorded in `HypsometryTest` as `CP2: the land's
  mean altitude fell with the base relief's long waves`; the margin's and the ocean floor's figures,
  read with the floor in the spectrum, are the entry above. 2026-11-07.
- **The plate stage's shallow interior water grew (CP2, measured; attributed in its fix round).**
  `InlandSeaTest`'s clause on the stage's present at the 29% cut against Earth's 0.0377 today fails
  on 5 of its seven worlds on CA1's head and 6 on CP2: seeds 8 and 22 and the site's world 0.064 to
  0.096, then 0.143 to 0.186. The floor's removal, not CP2's split and not the rifts: the one figure
  with the floor off reads as CP2 does (seed 8 0.187 against CP2's 0.186, 22 0.176 against 0.175,
  the site's 0.140 against 0.143), and the rifted crust holds 0.0002 to 0.0024 of the crust of it on
  any of the three, the rest unrifted platform within 200 m of the cut, two fifths of it within 50 m
  (`InlandSeaTest`'s control case; docs/DESIGN_LEDGER.md, CP2). The finished worlds' shallow interior
  water is 0.0004 to 0.0051 on both, the sediment filling the sags. 2026-10-31, CP2.
- **The sutures' hairpins at a lone coastal point (CA1b, measured; a recorded known failure).**
  Where a craton's land domain thins to one coastal point, the cratons' law puts both land
  crossings close to it, and the shores' flood, seeded at every coast at cost nothing, gives that
  point the sea beside it a lattice step out, so the line runs out to the coastal crossing and back:
  a hairpin about 75 km long whose tip reads its distance over almost a whole turn.
  `SutureFieldTest` keeps the clause running under "CA1b: the sutures' hairpins at a lone coastal
  point", its signature every coastal vertex past the census's 120-degree arc bar: 175.9 degrees at
  (-18.42, -106.22) and 146.2 at (11.36, 166.93) on seed 99, 172.4 at (-40.08, 7.87) on 718106,
  none on 7, 42 and 1234 (216, 310, 242, 180 and 190 coastal vertices a world). The two laws
  disagree because the land partition is a Voronoi partition in the cratons' metric over the land
  alone. Carrying the land's final costs off the coast continues it and hugs the coast wherever
  another domain's shore is nearer by sea: measured, coastal crossings rise from 75 to 131 a world to
  329 to 492, 157 to 305 of them on a lattice point (131 to 289 pinned there by `coerceIn`) in runs
  along adjacent coastal edges, and the coastal vertices over 120 degrees go to 2 to 8 a world, most
  of them the blocks' family's. Seeding at cost nothing re-inflates the sliver to a lattice width.
  No hybrid of the two on one edge is a law. The one law that cannot hug is one partition over the
  sphere, the cratons' own flood seeing the sea, which moves the land's labels and is a chunk of its
  own; the blocks' family's coastal line is the block margin's zero on land and has no offshore law
  at all. 2026-10-31, CA1b; 2026-11-07, its fix round.
- **A collision's age steps where a block's line crosses it (CA1b, flagged).** Every arc's age is
  its own pair key's hash (`TectonicHistory`'s `sutureAgeMyr`), so along one collision of two
  cratons the age, and the excess and reworking it sets, changes where a docked block changes the
  label on one side of the line: on land since CA1, and since CA1b's fix round off the coast too,
  where an arc that parts two cratons marks when those two touched on land whatever block either
  label carries (`SutureMarking.CRATON_PAIRS`). The collision of two cratons is one event; its age
  could be the craton pair's, with the block's docking an event of its own. 2026-11-07, CA1b.
- **An island of the supercontinent no craton reaches is the nearest shore's (CA1b, recorded).** The
  cratons' flood enters only the supercontinent, so an island of it holding no craton's seed is
  reached by none (one point on seed 99, 41.30 N 116.48 W). The shores' flood enters it from the sea
  round it, and the build gives it that shore's label, and with it that craton's formation age
  (2617.1 Myr ago in place of the unlabeled hash's 1511.5) and terrane; its reading does not move. A
  partition over the whole sphere, the hairpins' item, would give it its nearest craton by the same
  metric. 2026-11-07, CA1b.
- **A craton's crust worn away behind a trench read as an island arc (CA1b, measured; the owner's
  item; a recorded known failure).** A trench is classed by the one sample of its upper plate at the
  trench point (`growArcsAndWearForearcs`'s `continentalTrench`), which sets the arc's offset and
  width, and the forearc's wear reaches every sample of that plate within the offset. Where a
  continent's margin has a strip of its own plate's ocean floor in front, the trench is read as an
  island arc's and the continent's crust 76 to 185 km behind it is worn away as a forearc's: 8, 0,
  2, 3 and 2 samples on 7, 42, 1234, 99 and 718106 (51,200, 0, 12,800, 19,200 and 12,800 km2),
  every one a craton's original crust stretched at a rifted margin before; seed 7's are c461e937's
  to the sample, and 5 of 957b41a6's 6 there (the sixth crust the history built from ocean floor).
  `TectonicHistoryTest` keeps the clause running under "CA1b: a craton's crust worn away behind a
  trench read as an island arc", its signature every worn-away sample with the step it went at, its
  place to a hundredth of a degree, its craton and block and its area, so a loss that moves, heals or
  appears re-arms it
  (read by `HistoryReach` from the simulation's own steps and held to `CrustBudget.cratonCrustWornBehindIslandArcsAreaKm2`). The fix is the trench's
  classification read from the plate's crust within the offset, not the one sample; any change of
  who is worn goes into the wear's weight before the shares are normalized, never a skip after.
  2026-11-07, CA1b.
- **Lines born in straits (CA1b, measured).** 3, 9, 6, 3 and 3 coastal crossings a world lie
  farther than a neighbor's reach from any land crossing of their family, and 0.4% to 1.0% of the
  arcs within 300 km of land mark nothing, no collision on land being theirs (0.8% to 3.0% part a
  pair whose own two labels never touched on land). They bound the domains and mark nothing; whether a strait
  between two shores of the same supercontinent should ever weld is no law the history has.
  2026-10-31, CA1b; figures 2026-11-07.
- **A belt's taper toward a suture's termination (CA1b, considered, not built).** On Earth a belt's
  along-strike end is one of three things. A truncation by a later structure leaves the full
  cross-section to the cut, a length of nothing: the Pyrenees at the Gulf of Lion rift, the
  Appalachians under the Gulf Coast. A taper toward the plates' rotation pole has the pole's length,
  shortening going as the sine of the angular distance to it: the Pyrenees' about 150 km falling to
  near nothing at the Bay of Biscay over some 400 km, Iberia's pole lying there. A syntaxis turns the
  belt rather than ending it (Nanga Parbat). A belt's across-strike scale (its 100 km e-folding, the
  Himalaya's and the Alps' half-widths) is no along-strike length, and the assembly's welds carry no
  kinematics (their ages are hashed, their thickening uniform along a line), so a taper now would be
  a knob; a strait between two shores of the supercontinent is a truncation, and the reading already
  ends there. The law to build first is a rotation pole per weld. 2026-10-31, CA1b; restated
  2026-11-07.
- **`FibonacciSphereTest` is cited and does not exist (CA1b, flagged).** `FibonacciSphere.nearest`
  and `NEAREST_SEARCH_SPACINGS` rest on the lattice's covering radius being under one spacing,
  "`FibonacciSphereTest` measures it", and no such test is in the tree. CA1b's exact reading does
  not lean on it (it files arcs by their triangle's corner). 2026-10-31, CA1b.
- **`CrustBudgetTest` was cited and did not exist (CA1b, flagged).** `CrustBudget`'s KDoc said
  `CrustBudgetTest` holds the area's closing to the samples counted; no such test is in the tree.
  `TectonicHistoryTest`'s budget clause holds it on the five worlds, and the KDoc now says so. A test
  of the books alone, each term booked once where crust is made or lost, could still be written.
  2026-11-07, CA1b.
- **Seed 7's history loses more continent than Earth does (CA1b, measured; the owner chose the
  two-sided bar).** `TectonicHistoryTest`'s budget clause held the net area against twice Earth's
  rifted-margin gain (6.9%, so 0.1386) mirrored onto losses, and seed 7 read -0.1861 (957b41a6's
  -0.1290). Traced by mechanism (CA1b's fix round, `CrustBudget` now booking the wear at forearcs
  and in collision zones apart): every rate per kilometer of trench or collision zone and per Myr
  stands within its constant and Earth's, and the loss is collisional shortening on the course the
  closed sutures set, 4 splits and 3 welds against 7 and 5: 29% of the starting continent
  shortened in 200 Myr, 36% lost gross and 17% gained, the collision zones' integrated length
  2.65e6 km Myr (the queue item below). The owner chose (b): the bar re-derived two-sided, the gain
  side as it was on the net, the loss side Earth's gross loss over the span on the books' gross
  loss, 20.6% (the ocean margins' recycling, 2.5 km3 a year after Scholl and von Huene 2009, at the
  crust's thickness, 5.8%; the area a collision consumes, India's and Asia's crust in theirs from
  16.4 to 9.43 million km2 in 45 Myr after Replumaz et al. 2010, at that rate 14.8%). The figures
  first offered for it, recycling 5% to 7% and shortening up to 10%, about 15% to 17% in all, held
  a shortening figure no source was found for; Replumaz et al.'s is larger, and the collision
  zones' recycling lies inside the area they count consumed, so it is not added again. Seed 7
  fails it at 36% gross and stays red, unwrapped, as the record that it collides too much. The
  island arcs' item above takes 51,200 km2 of the loss. 2026-10-31, CA1b; 2026-11-07, its fix
  round.
- **The history's collision zones run twice Earth's length (TH1 queue; CA1b, measured).** Seed 7's
  collision zones integrate to 2.65e6 km Myr over its 200 Myr, a mean of about 13,000 km of
  collision at once, and 957b41a6's to 2.0e6, about 10,000 km, against the some 6,000 km Earth's
  crust-suturing zones are presumed to have averaged over the past, half the length under way since
  the early Tertiary (Scholl and von Huene 2009). How long a world's collision zones run, and so how much continent they shorten,
  is the history's: how many continents meet, how fast, and how long before they weld and stop.
  A chunk of its own, to read against Earth's over the last 200 Myr. 2026-11-07, CA1b.
- **A replayed erosion stage has no rounds for its observers to watch (SN1, when a caller needs
  both).** A record handed through `ErosionAccelerator.recordedStage` replaces the hydraulic
  rounds, so `onRound`, `incisionWatch`, `onReplay`, `weightSums` and the deposition log behind
  `LayerCapture.deposition` see nothing, and a geometry census of a restored world would find no
  deposits laid. No caller hands a record and an observer together today (the census and
  `LayerCaptureTest` generate afresh). If one ever does, the record carries the deposition log's
  mechanism per cell, or the observer is refused rather than left empty. 2026-10-31, SN1.
- **The history's own orogenies still draw from the lattice's cells (CA1, measured).** CA1 drew
  the assembly's sutures as lines between the lattice's points and read the crust's record as a
  mixture reworked by every change of thickness, so the record has no edge but its thickening's.
  The thickening of the history's own belts is still spread from lattice points: arcs and
  collisions from their trench and collision points (`spreadFromSources`), a rifted margin's
  stretching from the split's points (`stretchMargins`, whose path is a shortest path across the
  neighbors), and a back-arc's from its trench. On the four standard worlds at 1,024 rows the long
  straight runs (over 200 km) of the reworked share's half-level line lie within 4 degrees of a local
  lattice axis 1.54 times as long as on the flanks either side for those belts (lower bound 1.08,
  270 runs), against 1.14 (0.88) for the assembly's and 3.79 (3.13) for the assembly stamped on the
  lattice's cells as it was (`CrustMapGeometryTest`'s printout; the clause holds the whole, 1.26 and
  1.02). The same lines would serve them: a trench, a collision front or a split as the zero of a
  field between the points (`SutureField`'s), and their spreads from it. 2026-10-31, CA1.
- **The terranes' weak zones and the orogenies' kinds still rasterize (CA1, flagged).**
  `PlateStage.terraneBoundaryKm` measures from the map's cells where two terranes meet, and every
  categorical mark is a lattice point's (the assembly's at its suture's old 300 km, now measured
  from the line). Nothing draws either; the first softens the rock along terrane boundaries and the
  second sets a belt's softness and where the history splits plates and lets a back-arc heat. Both
  could read the sutures' line. 2026-10-31, CA1.
- **The design's suture fixture did not tell the cells from the line (CA1, measured).** Two cratons
  1,500 km apart across a line 3 and 33 degrees off the spiral's axis of step 233 at 24 degrees,
  their rough metric between: the 300 km contour's longest Douglas-Peucker run at a quarter of the
  spacing is 1,739 and 1,369 km from the line between the points, 1,176 and 913 from the lattice's
  cells, and 913 and 868 on a lattice four times finer. With the flood a true Dijkstra the boundary
  bends so gently that the contour runs straight for a thousand kilometers whatever draws it. The
  fixture held instead (`SutureFieldTest`) is a known line, the zero of the cratons' noise added to
  a great circle's distance: the drawn contour stands 12.8 and 12.3 km at worst off the true line's
  (bar a quarter spacing, 20 km; the bearings within an eighth), the cells 99 and 120. 2026-10-31,
  CA1.
- **The rift's basins are as old as their crust's apparent age (CA1, noted).** `SedimentFill` reads a
  basin's age as the median of its cells' crust ages, and the age is now the mixture, so a rift's
  basin on margin crust the stretching reworked to 0.8 reads a fifth of the craton's age on top of
  the rift's. A basin's sediment owed is linear in its age, so the mixture is that reading's own
  blend; whether a basin's age should be the event that made it is the sediment's question.
  2026-10-31, CA1.
- **The flexure's caps lose a tenth of a load on the pole row alone (the flexure's, later).**
  Isolated stage by stage on the processor (BR1's fix round): the caps' gather
  (`PlateOnTheSphere.gatherCap`) keeps 0.892 of a load on row 0 alone at every grid; the bend on the
  cap's nodes keeps all of what it is handed; the cubic return (`sampleCap`) reads back 1.059 of the
  nodes' bend on the cells' ground at 256 rows, 1.019 at 512 and 1.005 at 1,024, where the cells are
  as wide as the plate bends over or wider; and the assembly with the centering 1.000. So the whole
  comes back 0.945, 0.910 and 0.897 of Airy's, the gather's loss less the return's gain. A load on
  rows 0 and 1 comes back 0.997, 0.986 and 0.977; on rows 0 to 2 within 0.6% (`BeltReboundTest`,
  recorded on row 0 alone). The gather is a mean of the cells round a node, each read at its center
  under the tent: it keeps a uniform load uniform but not a load's volume wherever the centers miss
  the tent's own area, by 39% at the pole's node, where row 0's cells are wedges whose ground's
  middle is two thirds of a row out, and by 3 to 4% at nodes all over the cap, where the rows' rings
  cross its square grid. No small change makes the pair conservative (by a model of the cap path
  that gives these figures within two parts in ten thousand): the return made the gather's
  area-weighted transpose keeps the gather's 0.892, since it gives back the nodes' bend and not the
  load; the gather divided by the node's area instead of the weights it read keeps the volume but
  turns a uniform load into a ripple of 3 to 4% over the whole cap and 39% at the pole's node, the
  cap's grid printed on its bend; and a gather and return that integrate each cell's ground under
  the basis only on the rows by the pole move the share with the rows chosen (0.985 to 1.000 at 256
  rows for two to four rows), a knob. The pair that keeps both is each cell's ground integrated
  under the basis, in the gather and in the return, over the whole cap, on the processor and in the
  card's two shaders (`GpuIsostasy`), which a flexure chunk owns. 2026-10-31, BR1.
- **The belts' replay spreads its spoil over the planet instead of laying it at its outlets (the
  deposits chunk's).** The replay cuts rock and lays none, so its loss is one-signed and the
  flexure's centering takes the loss's planet-wide mean out of the bend: on seed 42 at 256 rows every
  cell of the map ends the window 728 m lower than an uncentered bend would put it
  (`BeltReplay.datumRiseMeters`), the replay's sea lowered with it so no coast moves for it, and the
  sea stage finds its level by the water's volume after. Earth lays a belt's rock in its forelands
  and fans, beside the belt. Handing the replay's spoil to the plate where it leaves the belts, as
  the rounds hand theirs in transit (`HydraulicErosion`), makes the mean near nothing and the
  foreland basin from the window's own sediment. 2026-10-31, BR1.
- **A rising belt is no load on the plate (S2's design question).** The belts rise compensated, the
  plate stage's Airy column, as the rounds' uplift does, so the thrust wedge's mass never bends the
  plate and the replay's fore-trough is its unloading's alone: on seed 42 at 1,024 rows the land 100
  to 200 km out from the young belts ends 46 m lower than before BR1, where the wedge and its spoil
  are the load of Earth's foreland basins. 2026-10-31, BR1.
- **One elastic thickness under every foreland.** `IsostasyConfig.elasticThicknessKm` is 30 km under
  every belt, where its own KDoc gives Watts's 20 to 40 km for mature continents and 70 to 90 for
  the Indian shield under the Ganges foreland. Since BR1 the belts' replay answers its loss through
  the same plate. 2026-10-31, BR1.
- **The thermal sweeps' count is the equator's cells of debris travel (R2 ground magnitudes,
  later).** `ErosionStage.sweepsFor` turns `ErosionConfig.debrisTravelKm` into sweeps at the
  equator's cell width, and material moves a cell a sweep, so east or west poleward debris travels
  `cos(latitude)` of the 1,875 km: a wall by a pole is left steeper than its slope allows where its
  apron is longer in the row's short cells than the sweeps reach. `ThermalAspectTest`'s polar mesa
  needed 10,000 sweeps to settle the rows by the pole where 1,500 settle the equator's twin (at
  1,500 the rows by the pole stood at 67 m a km). A count from the row's own step multiplies the
  stage's dearest pass near the poles and wants the settled skip's cost measured first; the two
  dilations of the skip make the worst case three tile rows a pole. 2026-10-31, R2 ground
  magnitudes.
- **The pole rows are level rings the rivers cannot cross (the pole-crossing chunk's).** On each
  row's own steps the rows nearest a pole are tens of meters east-west on the ground: the sweeps
  relax them to 60 m a km over 30 to 150 m steps, a one-cell catchment's `F` there is about 175 and
  the implicit update takes 99.4% of the drop in a round, and the transport capacity is hundreds of
  times the equator's along the row, so every load reaching them runs along the ring to its lowest
  cell and off the edge (`RoundMass.lostOffThePoles`, inside `lostToSea`). On the ground that is the
  law on the ground that is there; on the map it is a cap of level rows, because the routers seed
  both pole rows as outlets and no course crosses a pole (`GroundFrame.cellAt` is not the routers'
  yet). The belts' replay converges slowest there as its step halves: on seed 42 at 256 rows the
  cells poleward of 75 degrees put 86.0 m into the map's mean change of eroded meters a cell from
  the step to its half and 83.6 m from the half to the quarter (R1's head 78.8 and 60.6), where every
  band below 75 degrees halves (34.3 to 17.2 m within 30 degrees), and the flats' potential moves
  neither figure. `BeltReplayTest`'s convergence clause, which R1's head failed by 0.1% on its
  magnitude bar, fails on both bars (ratio 0.76 against 0.75). 2026-10-31, R2 ground magnitudes.
  BR1 reads the clause on the ground and in four bands of latitude, and answers the replay's loss by
  the plate's flexure every round in place of a kernel laid in cells every ten: poleward of 75
  degrees, on its own ground, the change falls from 457 to 378 m on d60c01d8 (ratio 0.83, 0.159 of
  the band's mean at a quarter step) and from 369 to 258 m on BR1 (0.70, 0.110), every band below
  halving or near it (0.50 to 0.62); the band's share is recorded against the clause's 0.10. At an
  eighth of a step it falls again, to 144 m (0.56, 0.058); at 512 rows it reads 0.79 and 0.167 (BR1's
  probe). The kernel was not the polar cause, as the design's toy model had it: the change is
  spread over the rows from 79 to 87 degrees, not the pole rows alone. BR1's fix round: neither are
  the slopes' exchanges between rows, now a volume on the ground (0.703 and 0.1106 after), nor the
  quarter step's doubled sweeps (the replay's sweeps' entry; scheduled by the year, 0.712 and
  0.1119). With only the stream-power update's courant number read over the equator's step on every
  row, the routing and everything else as they stand, the band reads 0.673 and 0.0919, under both
  bars, its mean cut 1,570 m against 2,345: the band's excess is that courant number, a step east or
  west there being a seventh of the equator's on the ground and less, so the law cuts the band
  deeper and the replay's step resolves it more coarsely than anywhere else. That is the law on the
  ground and not a defect of it; a step divided where the courant number is large, or a finer
  step on the young belts (the replay's step entry), would bring the band under the bar.
- **The erosion moves height per cell, not volume on the ground (the deposits chunk's).**
  `HydraulicErosion`'s `totalMass` and `raise` and `DeltaFan`'s lobe conserve height per cell, so a
  load lifted at 70 degrees and laid at 30 is 2.5 times its volume where it lands. R2 put the rates
  and the discharge on the ground and left the volumes; the mass budget `DepositionTest` holds is the
  field's unit. 2026-10-31, R2 ground magnitudes. The belts' replay books its volumes on the ground
  since BR1 (each row's own cell area), and since BR1's fix round its slopes' sweeps move a volume
  between rows (`BeltSlopes`: the law's height times the harmonic mean of the two cells' ground); the
  rounds' sweeps (`ErosionStage.thermalSweep` and the card's) still move height per cell between rows.
- **The ice's catchments count cells (the glaciation's, later).** `GlaciationStage` gathers the
  frozen ground draining through each cell in cells of the grid and holds it to
  `GlaciationConfig.minCatchmentKm2` and `fullCatchmentKm2` over the equator's cell area, so a polar
  glacier's catchment is counted `1 / cos(latitude)` too large. 2026-10-31, R2 ground magnitudes.
- **Other walks and windows still in the equator's cells (later, each with its stage).** Each counts
  a step east, a window or a kernel in the equator's columns on every row, so near a pole it is
  `1 / cos(latitude)` too long on the ground or too narrow:
  - deposits: `DeltaFan`'s lobe reach, offsets, heading and walk (`deltaReachCells`, `columnOffset`,
    `reachRows`, `rim.groundSteps`; already the item on the foreset disc and the scour blur);
  - plates: `PlateStage`'s seamount cones (`stampSeamount`), its hotspot chains, `arcAlongRun`'s
    walk on `config.groundSteps`, and its box and Gaussian windows;
  - terrain: `TerrainStage`'s FFT integration, relief band, row scale and smoothing window, and the
    noise lattice (`GroundLattice`), which wants a noise read on the sphere (the item above);
  - glaciation: `localRelief`'s disc and the troughs', cirques' and run-outs' widths;
  - the sea: `DrownedValleys`' width share of a cell, and `SeaChannels.seawardSteps`, which reads the
    way to the open sea on `config.groundSteps` and so favors meridians;
  - climate: `ClimateStage`'s box blurs and its wind slant;
  - rivers: `ChannelInitiation`'s channel-head gradient, `BasinPartition`'s border lengths,
    `LittoralGrading`'s rise per ring, and `SedimentFill.ForesetReach` (`RiverStage`'s course
    lengths moved onto each row's steps in R2, and the belts' rebound kernel went with BR1);
  - drawing: the relief shading's slope, openness and horizon, the engraving's hachures, the
    rasterizer's relief, arrows and isobaths, the graphics card's raster (`uRowScale`), and
    `RiverSelection.courseKilometres`.
  The flood's own staircase (`FLAT_GRADIENT_STEP`, a count), the Rho8 draw, the smooth field's sheet
  lattice and `SeaChannels.OpenBlock`'s pen are the sheet's by design. 2026-10-31, R1 row steps.
  R2 left `PlateStage.arcAlongRun` and `SeaChannels.seawardSteps` here: each measures a length on
  the ground and reads it on the sheet, and neither is a magnitude the erosion spends; the first is
  the history's, whose fix is `GroundFrame.distanceKm` along the centerline it already builds, and
  the second the shelves', judged by a render of a polar passage. 2026-10-31, R2 ground magnitudes.
- **Rivers into a balanced basin hold their bearing more, near the poles (R1 row steps, traced;
  `LakeWaterBalanceTest`).** "Rivers into a balanced basin wander like any other river" reads 1.323
  against its 1.25 (R1's base 1.171): the share of a drawn river's steps that repeat the step before,
  on rivers ending in an endorheic lake or playa, over the same share on rivers ending in the sea, on
  seed 1 at 512 rows, seed 718106 at 1,024 and seeds 42 and 1234 at 512. The jitter
  `LakeWaterBalance.routeIntoWater` routes a closed floor over is not the cause: re-running the river
  stage on the head's worlds with the jitter's slope read over the sheet's steps reads 1.322, with no
  jitter 1.323, with a jitter laid on the ground (a value noise read at each cell's point on the
  sphere) 1.317, and with the whole re-routing on the sheet's steps 1.304. With the river stage's own
  router (`FlowRouting.flowDirections`) on the sheet's steps and everything else as built it reads
  1.157. The rivers into balanced basins are polar: 4,145 of the clause's 4,595 steps lie poleward
  of 60 degrees (the base 3,060 of 3,456), against 31,916 of the sea's 166,929, and there their share
  rose from 0.600 to 0.691 (the sea's from 0.538 to 0.572; below 60 degrees 0.505 to 0.518 against
  the sea's 0.495). It is the entry beside the sheet mask's edge, "Near 80 degrees an eastward fall
  draws as lines along the rows", read in grid steps: a course on each row's steps near a pole takes
  many short steps along a row between its diagonals, a straight bearing in steps that curves on the
  ground. Matched to the endorheic steps' latitudes, the sea's share reads 0.564 on the head and the
  ratio 1.194 (the base 0.533 and 1.106). The clause stands failing; whether it reads its steps on
  the ground, matches its control's latitudes or waits for the polar draw is the owner's question.
  2026-10-31, R1 row steps. On R2's head the clause reads 1.176 and passes: with the channel heads
  on the ground fewer polar courses are drawn, and the rivers ending in an endorheic lake take 2,292
  steps where R1's took 4,595 (straight share 0.586 against the sea's 0.498); the polar parallels
  are thinner, not gone (docs/DESIGN_LEDGER.md, R2 ground magnitudes). 2026-10-31, R2 ground magnitudes.
- **The comb census reads a reach along a row in the equator's cell width (R1 row steps, measured;
  `CombGuardTest`).** `CombCensus` counts a reach along a row at `config.cellWidthKm` a step and a
  channel's length on `config.groundSteps`, the equator's at every row, so poleward a reach along a
  row reads `1 / cos(latitude)` too long and a column's partner is looked for too far across. On
  each row's steps the courses take more steps along the rows at latitude, as they should, and the
  census reads them as comb. On the calibration planet at 512 rows (R1's base, 89562028 as 9442cefe,
  against the head): sustained reaches down a column and along a row 0.823 and 0.630 km per
  1,000 km2 against 0.440 and 1.201 on seed 7, 0.268 and 0.460 against 0.111 and 0.783 on seed 42;
  combed 0.086 and 0.023 against 0.050 and 0.093, 0.046 and 0.003 against 0.005 and 0.032, the comb
  turned from the columns to the rows. The flanks' clause stops first on the network, which has
  thinned past its floor on the base too (seed 42 22.05 km per 1,000 km2 on the base, 20.24 on the
  head, against 60.51 / 1.35). The control "the comparison sees the half-height cell's comb down the
  columns" passes on the base and fails on the head: on the 512 by 512 grid seed 7 reads 0.14 down a
  column and 0.03 along a row and seed 42 0.02 and 0.01 (the base 0.18 and 0.02, 0.09 and 0.01),
  likeliest because a half-height cell is near square on the ground where its row's cosine is near
  a half, and routed on its row's steps combs the columns less (not traced further). The census on each row's own widths,
  and a control that still shows a comb the guard must see, are a re-record's. 2026-10-31, R1 row
  steps.
- **A course cannot cross a pole row (later).** `FlowRouting`'s neighbors stop at rows 0 and
  `height - 1` and the fill seeds both pole rows as outlets, while the sphere (`GroundFrame.cellAt`)
  continues across. On each row's steps a step east on row 0 is 30 m at 1,024 rows, so the lowest
  cell of the top ring collects the ring's water; the sphere case reads the last two rows apart and
  does not hold them (`RoutingGroundTest`). The pole rows are ice or sea on every standard world.
  2026-10-31, R1 row steps.
- **One forest shade for every closed canopy (LT1, the owner's decision; a later item).** The
  Satellite style draws every closed canopy as Earth's closed forest, the mean in linear light of
  six endmembers off Blue Marble Next Generation (`SatelliteGround.CLOSED_CANOPY`, #18270A). Those
  samples put the Amazon's and the Congo's terra firme, northwestern Ontario's spruce and the West
  Siberian taiga within a few percent of one another in luminance (0.014) and the Ozark and
  Appalachian broadleaf forests about 1.5 times brighter (0.020 and 0.023); a darker jungle than the
  temperate forest, from those samples, is for later. 2026-10-30, LT1.
- **The open boreal's fens and lakes, then the boreal endmember switched back on (LT1c).** The open
  boreal ground (`SatelliteGround.BOREAL_OPEN_GROUND`) is off by default
  (`SatelliteGround.Terms.borealOpenGround = false`), the code kept: with it on, the boreal's finest
  bands and dark share read 0.046, 0.057, 0.054 and 0.077, further outside Earth's spread than
  LT1b's 0.065, 0.075, 0.066 and 0.100, because Earth's open boreal is unmixed with fens and lakes
  darker than its forest and the worlds' wet ground does not draw them yet. First draw the fens and
  lakes of the open boreal (a wet ground darker than the canopy there, with the drainage proxy's
  saturation span recalibrated), then default `borealOpenGround` back to true and re-measure the
  boreal records in `LowlandTextureTest`. 2026-10-30, LT1c.
- **The lowlands' texture outside Earth's spread (LT1, LT1b and LT1c, measured; recorded in
  `LowlandTextureTest`).** Pooled over seeds 42, 7, 99, 1234, 1066 and the site's world at 1,024
  rows, five classes do not sit wholly inside Earth's 16th to 84th percentiles. The **rainforest**
  reads 0.031 and 0.024 of fractional contrast at 62.5-125 and 125-250 km against Earth's 0.039 to
  0.081 and 0.042 to 0.094 (0.016 and 0.019 before LT1b), its dark share 0.009 against 0.09.
  Earth's rainforest texture is not mostly its floodplains' open water: the cells that hold water,
  wetland or an open patch are its light side and explain 41 percent of the Amazon's variance and
  25 percent of the Congo's, and the rest, rms 7 to 10 percent, lies inside pure canopy, where its
  dark cells are dark in six to nine of the composite's twelve months: a single year's cloud and
  haze residue and phenology no field predicts. LT1b draws the part a world's fields carry (the
  floodplain forest, the seasonal canopy), which at 62.5-125 km is the square root of the Amazon's
  explained share of Earth's median, 0.035; the bands are reported, not judged. The **boreal**
  lowlands' finest band (0.065 against 0.069 to 0.133) and dark share (0.100 against 0.172 to
  0.293) fell outside at LT1b, when the open cover became the grass itself rather than grass with
  its soil counted twice (`SatelliteGround.GREEN_COVER`): the openings and mires no longer read far
  lighter than the canopy (diagnosed on seeds 42 and 1234: neither the dormant straw nor the canopy
  word moves them by more than 0.02), and the class's mean, 0.028, came nearer Earth's 0.017 to
  0.022. LT1c sampled the boreal openings' own ground, moss, shrub and open larch
  (`SatelliteGround.BOREAL_OPEN_GROUND` #272E14, 0.024, between the canopy and the grass), which
  brought the class's mean to 0.023-0.031 and took every boreal figure further from Earth's: 62.5-125
  km 0.046, 125-250 km 0.057 and 250-500 km 0.054 (the last two now outside, against 0.059-0.125 and
  0.054-0.140) and the dark share 0.077. Earth's boreal texture is darker than its forest, not
  lighter: on the Canadian Shield the cells unmix to fens at 0.009 and lakes at 0.004 against closed
  forest at 0.013, and the worlds' wet ground (`WET_GROUND`, 0.023) reads a little lighter than
  their canopy. A darker wet ground under the boreal, and the drainage proxy's saturation span
  (calibrated against the boreal dark share with the old cover), are the open items; the owner may
  also prefer the open boreal ground off (`SatelliteGround.Terms.borealOpenGround`) until then.
  It is off by default since 2026-10-30; the entry below is the way back on.
  The **tundra**'s dark share, 0.16 against 0.218, wants the ponds of LT2; its two longer bands, 0.103 and 0.127 against 0.074 to 0.099 and 0.053 to 0.080, are the
  class holding cold, arid ground far from the tree line, and its finest is just short. The
  **savanna** and the **steppe** are more contrasty than the Sahel and the Great Plains at LT1b
  (125-250 km: 0.147 and 0.153 against 0.068 and 0.083; dark share 0.28 and 0.29 against 0.12 and 0.17) and
  about twice as bright (0.225 and 0.239 against 0.139 and 0.125): their cover is a few tenths of
  the ground and the bare ground between, the dry country's soils, is brighter than Earth's under
  its grass. Earth's own bare deserts read as bright as the palette (class 60 at 0.9 or more: the
  Tenere 0.39 and the Djourab 0.42 against `REG` 0.47 and `SAND` 0.57; the Tanezrouft and the
  Grand Erg Oriental, outside the land-cover tiles, 0.31 and 0.40 unmasked), so the open question
  is the soil under a grassland's grass and the cover's share there, not the desert's colors. At
  LT1c the woodland's share of the floodplain took the dark ribbons out of the dry country: the
  steppe's 62.5-125 km band came inside (0.097 against 0.055-0.107) and the others nearer (125-250
  km 0.131, 250-500 km 0.106, dark share 0.264), the savanna's too (0.091, 0.127, dark 0.251), but
  both grew brighter (0.248 and 0.238, 1.98 and 1.71 times Earth's).
  2026-10-30, LT1, LT1b and LT1c.
- **The dormant straw undercounts a tallgrass prairie's year (LT1b, measured).** The straw byte
  counts the snow-free months below 5 C as dormant (`SatelliteGround.strawShareOfSnowFreeYear`),
  from the warmest and coldest months' sinusoid. For the Flint Hills (26.7 and -1.6 C) it gives a
  fifth of the snow-free year (0.198), where Blue Marble Next Generation's snow-free year sits 0.47
  of the way from the growing season's tone (May and June, luminance 0.053) to the dormant one
  (March and November, 0.074): the prairie's late summer senesces and its spring greens late, which
  a dry season's share of the rain does not see in a summer-rain climate. 2026-10-30, LT1b.
- **Two Satellite clauses moved by LT1b and LT1c, for the one re-record.** At LT1c "colder summers
  bare more alpine rock" reads 3.5 then -5.7 (a fall of 9.2 against 10) and "more living cover is
  greener ground" 9 cells less green; the LT1b figures follow. On seed 969495 at 512 rows,
  "colder summers bare more alpine rock" reads the opened ground's green less red 3.4 then -5.7, a
  fall of 9.1 against its bar of 10 (the base read 1.7 then -8.5, 10.2): the green cover and the
  rock now sit nearer in green less red than the old brown cover did. "More living cover is greener
  ground" reads 10 cells less green (28 on the base, armed at 0). 2026-10-30, LT1b.
- **The scarp woodland draws a fifth of Earth's slope (LT1c, measured, reported).** Earth's natural
  dry Great Plains gain tree share +0.070 per 100 m of ground above the regional mean, through the
  band-pass the worlds read (`SatelliteGround.WOODLAND_PER_RELIEF_METRE`); the worlds' steppe cells
  gain drawn cover +0.011 to +0.014 per 100 m, because the density band and the aridity gate weigh
  the term below one over most of a steppe, the local mean is taken off it and the relief is clamped
  by a hyperbolic tangent. The contrast it makes does fall with the relief as Earth's does (-0.053 to
  -0.072 per 100 m on five worlds, -0.032 on the site's, against Earth's -0.045 by the box residual
  and -0.078 by the band-pass). Not tuned; the slope is Earth's. 2026-10-30, LT1c.
- **The woodland's share of the floodplain is a cell's, not a floodplain's (LT1c, measured).**
  `WOODLAND_SHARE_OF_FLOODPLAIN`, 0.032, is the tree share of whole natural valley-floor cells of the
  Great Plains at 20 km, of which the floodplain is only part, so the woodland drawn across the
  worlds' grassland and savanna rivers of 10-100 km3 a year is 0.75 to 1.55 km wide (median) against
  Earth's 1 to 7 km of gallery trees, the low end. A share of the floodplain itself wants the
  floodplain's own extent in Earth's valley cells, which the 20 km land cover does not give.
  2026-10-30, LT1c.
- **Wetland fans where an arid trunk spreads onto a flat floor (LT1e).** The riparian law (LT1d)
  draws a natural desert river as Earth's own is at 20 km, a faint thread; what makes the dry
  country's rivers visible from space are the seasonal wetland fans an exotic river spreads where it
  leaves a confined valley onto a low arid basin floor (the inner Niger delta, the Okavango, the
  Sudd, the Ili and Syr Darya deltas). Four of them, read whole-cell off the LC100 and Blue Marble
  arrays, all read 0.57-0.59 of their surround's light (0.45-0.68 by month), wetland 0.13-0.64 and
  water 0-0.3 of the cell, so the fan is a share of a dark endmember over the upland's own ground
  (a palette slot, Y 0.062-0.15 by climate). First a census of candidate sites on the six worlds
  (an arid trunk, slope under Earth's fan gradients, a flat floor below its region, discharge over
  the Tarim's 5 km3 a year, or the reach above a terminal lake or playa); if the count is near zero
  the matter is the generator's, to be reported rather than drawn around. 2026-10-30, LT1d.
- **The riparian belt's own tone (LT1d, measured, not drawn).** The arid belt draws as
  `RIVER_WOODLAND` and `WET_GROUND`, LT1c's pair, because its tone at a tenth of a cell does not
  unmix reliably: the Sahel's six largest-excess cells return the upland's own tone (#A48F62), and
  Central Asia's 17 (April to October, excess over 0.15) a dark green #454606, Y 0.056, 2.5 times
  lighter than the pair. A seasonal-wetland endmember sampled for LT1e's fans may serve the belt by
  the same drought weight, if the owner wants it then. 2026-10-30, LT1d.
- **The desert belts draw two to three times Earth's (LT1d, measured, reported).** The worlds'
  floodplains read 22-36 km across their desert rivers of 10-100 km3 a year (summed across the
  channel), three to five times the Nile law's 6-8 km for the same water, so the riparian law's 0.20
  lays 2.8-4.7 km of woodland across them against Earth's natural belt of 0.8-1.7 km, and a channel
  cell reads 0.77-0.82 of its flanks' light against Earth's natural 0.92-1.03 (0.86-0.95 before the
  law: the S1 corridor's cured straw, anchored on the irrigated Nile, already darkens it). The share
  is Earth's; the floodplain's drawn width is the open question, with the corridor's two-cell floor
  (`NARROWEST_DRAWN_CORRIDOR_CELLS`) and the shares of neighboring channels counted across.
  2026-10-30, LT1d. **Closed at LT1e-1**: the cause was the corridors' square-root strength, which
  drew a sub-floor corridor at the geometric mean of its width and the floor's. At the law's area
  the floodplain reads 10-13 km across those rivers (22-28 km before), the woodland 1.47-2.06 km
  (Earth's natural 0.8-1.7) and the channel cell 0.93-0.95 of its flanks (Earth's natural
  0.92-1.03; the site's world 0.85). 2026-10-31, LT1e-1.
- **The census cannot show the corridors' floor (LT1e-1, reported; the owner decides).** The
  floor (`NARROWEST_DRAWN_CORRIDOR_CELLS`, two cells) spreads a sub-cell corridor across its channel
  cell and neighbors at its own area, so it widens nothing; its stated reason is to keep corridors
  off rows of single cells. With the floor dropped the raw floodplain's layers at 0.05 and 0.2 read
  clean on all six of the deep tier's worlds at 1,024 rows, so the census does not show that
  reason; the floor stays on it, by the brief's rule (no removal on a non-result). 2026-10-31, LT1e-1.
- **The riparian law's census reads its control only on wider corridors (LT1e-1).** At the
  corridors' area the law's color on a drought stepped along the rows falls under the census's
  levels (a tenth and a twentieth of the light) on all six worlds; on the square-root corridors it
  is caught on all six, so the control is drawn there. A finer level would let the census hold the
  law's color at its area, if the owner wants it. 2026-10-31, LT1e-1.
- **Corridors near a cell wide draw under the law on some bearings (LT1e-1, measured).** The area
  law's strength stops at a whole cell and a corridor at or past its floor is drawn by its own
  overlap, as before the law, so near the floor the diagonals and the polar rows' reaches draw less
  than their area: at a half-width of 0.9 of a cell 0.85 on the equator's diagonals, 0.92 along a
  row and 0.97 on a diagonal at 60 degrees; at a whole cell 0.77, 0.83 and 0.88 (`SatelliteStyleTest`
  prints the table). Rivers past about 500 km3 a year at 1,024 rows. A fix carries the excess into
  the overlap of every corridor past its floor, which the area law kept to the bit. 2026-10-31, LT1e-1.
- **The reach factor reads the step to the receiver only (LT1e-1).** A channel's length in its
  cell is half the step in and half the step out; the factor reads the step out, so a reach that
  turns from a diagonal to an axis draws its turning cell at the out-step's area. Exact on straight
  reaches (within 0.0005 at 0-70 degrees). 2026-10-31, LT1e-1.
- **The cold deserts' floodplains take the humid share (LT1d, reported).** The drought the riparian
  law reads is attenuated from a mean annual 0 C to -10 C and zero below (`ClimateTint.coldness`),
  so a cold desert's river draws nearer the humid share: per world 0 to 1,367 floodplain cells under
  De Martonne 10 lie at 0 to -5 C (mean drought 0.80-0.87), 0 to 1,048 at -5 to -10 C (0.16-0.42)
  and 0 to 599 colder (drought 0). Earth's cold arid rivers (the Tarim's upper reaches, Mongolia's)
  were not measured; whether their belt follows the dryness or the cold is open. 2026-10-30, LT1d.
- **The drawing restates Koppen's aridity line (LT1c).** The scarp woodland's and the open boreal
  ground's moisture gate read `SatelliteGround.aridityRatioOf`, a copy of
  `ClimateStage.koppenAridityThresholdMm`'s figures, which are private to the generator and which
  a drawing chunk may not touch; `SatelliteStyleTest` holds the copy to the classifier's verdicts
  cell by cell (0 cells unlike it on seeds 969495 and 42 at 512 rows; cells whose July and January
  lie within a degree are not asked, the copy reading the months where the classifier reads the
  half-years). A chunk that may touch the generator could expose the classifier's own line and
  retire the copy. 2026-10-30, LT1c.
- **The world's total cover cannot hold the scarp woodland to account (LT1c).** Over a whole
  world's land the term's leak, even without its local mean and lifted by two hundredths of its band,
  moves the total cover by under half a percent, so the conservation clause holds the steppe's
  cover as well, where the same control moves it by more than a hundredth. 2026-10-30, LT1c.
- **A river's green corridor reads the equator's cell for its discharge (LT1, recorded; the river
  stage's).** `SatelliteGround.riverCorridors` turns `RiverResult.flowAccumulation`, millimeters
  summed over cells, into cubic kilometers by the equator's cell area, because the stage keeps no
  area per cell; near a pole the corridor is drawn a little wider than its water makes it. LT1's
  own drainage (`SatelliteGround.drainageOf`) accumulates over each cell's ground, but the corridor
  keeps the stage's figure, which carries the lakes' water balance the drawing's own sum does not.
  2026-10-30, LT1.
- **The drainage proxy unspread is not caught by the census (LT1, measured).** Thresholded raw, the
  index reads clean on every detector at 512 rows on seed 42 (isotropy 1.00, 1.02, 1.09 and 0.97
  against the grid's bearings), so the census's proof for the wet ground's layers is the two ruled
  controls, a field ruled along the rows and one along a diagonal, each caught by isotropy, aligned
  sides and combs (`SatelliteStyleTest`). 2026-10-30, LT1.
- **The back-arcs' heat is most of why the worlds keep more of their crust dry than Earth
  (TH1-3b, measured; the back-arc heat's share is outside TH1-3b).** On its own crust map the
  standard four keep 0.764 to 0.797 of their continental crust dry at 512 rows (TH1-3: 0.791 to
  0.809), against Earth's 0.67 to 0.71 to the boundary of the ocean's crust (Heine, Yeo and Müller
  2015). Taken off TH1-3's finished ground with Earth's water poured on again, the hot back-arc's
  buoyancy (`PlateStage.backArcHeatMetres`, beyond the stretched crust's own heat) leaves 0.57, 0.61,
  0.77 and 0.55 of seeds 42, 7, 8 and 99 dry; it stands above 200 m on 0.54 to 0.60 of the standard
  worlds' crust (0.32 on the assembled seed 8), over twice Earth's mobile belts' quarter (Hyndman,
  Currie and Mazzotti 2005), so the margins it lifts are land where Earth's are shelf. Its excess over
  Earth's share alone would close the deficit. The same readings give McKenzie's heat in the stretched
  crust a hundredth. Where it shows: the coast stands about 90 km inside the crust's edge, the crust
  edge's column at about -2,800 m, and the worlds build 0.3 to 0.4 of their water under 200 m on ocean
  floor beyond their crust's edge, where Earth's shelves stand on its stretched crust. Earth's figures
  on ETOPO5 at 512 rows, the crust read to the 2,000 m isobath: 0.718 dry and 0.124, 0.043, 0.038 and
  0.078 under 0 to 200, 200 to 500, 500 to 1,000 and 1,000 to 2,000 m; its water under 200 m between 50
  and 300 km from land 0.0277 of the sphere (the broad shelves) against seed 42's 0.0138 (TH1-3:
  0.0084). Recorded in `DrownedCrustTest`. 2026-10-27, TH1-3b.
- **The worlds' trenches run three to four times Earth's length below 6 km (TH1-3b, measured).** A
  trench's outer wall is now the broken plate's bend (`PlateStage.brokenPlateDeflection`), and the
  water deeper than 6 km fell from 0.0266 to 0.0207 of the sphere on seed 42 at 512 rows (from 112 to
  96 km wide, 145,000 to 139,000 km of edge) against Earth's 0.0053 on ETOPO5 at the same grid (62
  km wide over 52,000 km, Bird's (2003) 51,310 km of subduction zones). What remains is the length,
  the history's (its continents meet about Earth's trench, `TectonicHistoryTest`, but its arcs and its
  dispersing worlds' trenches add more), the forearc's wall on an island arc, which keeps its old
  274 km profile because it holds the arc under water, and the axis's depth: 0.0089 of the sphere
  deeper than 7 km against Earth's 0.0007, the stamp's 3,900 m at full strength standing whole on a
  cell where Earth's narrow axis averages to about half that over a 39 km cell. Raising the deep
  water to 6 km on TH1-3's finished ground moved its crust 0.05 to 0.18 drier on the static reading,
  but regenerated with the bent wall the land moved with the sea (the rounds grade the land to the
  stand they see), and the crust's dry share moved by under a hundredth. 2026-10-27, TH1-3b.
- **The margins' sediment builds shelves along ridges and arcs far from the coast (TH1-3b, seen and
  measured; not changed).** `SedimentFill.fillTheShelf` fills the sea floor round each mouth the
  cheapest room first, and the cheapest room beyond a narrow shelf is often a ridge's crest or an
  arc's, so a shelf that reaches one runs along it: on seed 42 an island's shelf runs some 400 km
  along what the elevation view shows as a ridge's crest, a flat light-blue platform in open ocean. The water under 200 m on ocean crust (the
  crust map's continental share under 0.05) is 0.0216, 0.0280, 0.0152 and 0.0114 of the sphere on
  seeds 42, 7, 1234 and 99 at 512 rows, 0.23 to 0.45 of all their water that shallow (TH1-3: 0.0135,
  0.0186, 0.0048 and 0.0079), the quiet land's sediment adding to it. Earth's ridges carry no shelf:
  a river's sediment builds out from its mouth and what passes the shelf's edge runs down the slope
  to the deepest floor near it, as turbidites fill the abyssal plains. The fill wants a transport
  distance from the mouth, or the slope's own gravity flows, in place of the cheapest room
  anywhere the sea reaches. 2026-10-27, TH1-3b. **TH1-3c:** measured, the cheapest room was not the
  whole of it: the shelves that met pooled what they had, so on seed 1234 one shelf of 15,297 mouths
  filled 95,338 cells and laid every shallow cell its ocean crust holds. Each mouth now builds its
  own shelf, its front advancing at the flux it is given over the foreset it must build (the delta
  front's condition in Parker's DeltaBW model, `SedimentFill.fillTheShelf`), and fronts that meet stand side by side; a shelf shut
  in passes what it has into the shelves it met. Water under 200 m on ocean crust beyond 259 km of
  the crust: 0.0035, 0.0045, 0.0011 and 0.0006 of the sphere on 42, 7, 1234 and 99 at 512 rows
  (TH1-3b 0.018, 0.021, 0.0125, 0.0094; Earth 0.00045 through `OpenOceanShelfTest`'s instrument).
  What is left is islands' shelves run out along the crests they stand on, sediment-built
  (shallow before the sediment: 0.00015 and 0.00001 on 42 and 7), not the arcs' own relief: a
  front fed evenly along its whole length runs fastest where the water is shallowest, and a crest's
  is. Recorded in `OpenOceanShelfTest`; the next entry is what would take them. **TH1-3d:** most of
  what was left was pools. A shelf shut in passes what it has to the shelves it met, and the pool
  built on the clock its members had kept, so it spent everything round whichever of its cells
  that clock reached first: seed 7's round disc off its northern peninsula at 1,024 rows was 4,866
  cells a pool of 955 shelves along 240 rows of coast took, beside the trench's end and not across
  it, and pools took 73% of that world's shelf on ocean crust. A pool now starts again from its whole
  edge on a clock of its own, any front may take a cell a spent shelf waits on (a pool kept off them
  built out over the deep water beyond and stood off its coast across a moat), and the trench's
  line is closed (`ShelfLobeTest`). Water under 200 m on ocean crust beyond 259 km of the crust:
  0.00095 of the sphere pooled over the four at 512 rows (TH1-3c 0.0025; Earth 0.00045), still
  recorded: islands' shelves along crests and pools' bands on coasts whose crust is narrow (the
  entries below). 2026-10-28, TH1-3d.
- **Chains of round drowned pits along the site world's valleys (TH1-3b, seen and traced in part;
  not changed).** The five round "lakes" in the site world's western valley (TH1-3) and the new
  chains of them along two river courses through its central desert are not lakes: none of their
  cells is a lake's, and every one is sea joined to the open ocean, 734 to 1,303 cells of it in the
  three boxes read at 1,024 rows, on no rift crust, under 500 to 700 m of the margins' and basins'
  sediment on the mean. They are closed pits in the eroded ground below the stand, joined to the sea
  along their valleys (the cut that drains a drowned basin's outlet once, `SeaLevelStage`, is the
  likeliest join), and drawn as sea. TH1-3b's
  plains stand the interior lower and flatter and the sea 160 m higher on that world, and more of
  its pits fall under the stand. A basin nested in a plain and spilling lower than the plain's
  surface is laid after the plain, which does not claim a basin not yet laid, so the pit is left
  open inside the filled plain; on Earth a plain's rivers fill the lows within it. Not measured
  apart from that reading of the code. 2026-10-28, TH1-3b. **TH1-3c, traced and fixed:** none of the three
  candidates. Every pit cell's crust is mixed (continental share 0.05 to 0.99, median 0.77, on no
  stretched crust), against 1.00 on all 7,456 cells of the filled plain round them: each pit is a
  stray point of the history's ocean floor along an old suture, a round dip in the crust map as deep
  as an ocean's on the plate stage's ground. The sag's sea took them as the margins' sea (only
  wholly continental crust was a cratonic sea's), which the shelf grades to 130 m under the stand
  from the few mouths that reach it, so the sag filled to a plain round them and left them standing
  under it (29 m of sediment on the median against 802 on the plain). Now every piece of sea that
  is not a craton's but the largest is the sag's it lies in (`SedimentFill.labelCratonicSeas`), and
  fills with it: the chains are plain. Guard: `DrownedPitTest`. 2026-10-28, TH1-3c.
- **A shelf's front is fed as evenly along a narrow tongue as along a broad lobe (TH1-3c, measured;
  recorded in `OpenOceanShelfTest`).** `SedimentFill.fillTheShelf` advances each front at its
  supply over the foreset in front of it, the same flux at every point of it. On a diffusive topset
  the flux reaching a front is what the topset carries there, and a tongue of shelf along a crest
  loses what it carries over both its flanks: in a strip of width w with its sides open to the
  slope, the flux along it falls as exp(-pi x / w), so a tongue cannot run more than a few of its
  own widths. An island's shelf on a ridge's crest still runs out 200 to 300 km along it (seed 42's
  mid-ocean island, seed 1066's central ridge). Taking it needs the topset's flux solved, a
  per-cell diffusion over each shelf with its card path (docs/CONVENTIONS.md), not a weight on the
  march. 2026-10-28, TH1-3c. **TH1-3d:** each take now pays for the foreset it casts, flanks and all
  (`SedimentFill.Foreset`), and the tongues did not move: seed 42's island tongue runs 113 cells
  from its island's coast at 1,024 rows on both trees (its piece 4,561 cells at TH1-3c, 3,577 now),
  and seed 1066's central line runs 167 cells through itself on both, touching no coast (read off
  the elevation renders; the next entry but one says why the flanks shorten a shelf only through
  its supply). Recorded in `ShelfLobeTest`: open-ocean shallows more drawn out than Earth's most
  drawn-out island shelf (4.63 lengths of its width at 512 rows) 0.00064 of the sphere pooled over
  the four (TH1-3c 0.0012; Earth none). **For the next shelf chunk,
  the topset's flux solved:** the sediment flux over each shelf's topset as a diffusion from its
  mouths (sources at the mouths, the shelf's open edge where the flux leaves for the foreset), an
  iterative per-cell solve over every shelf at once, so a pass over the whole map with its card
  path behind the accelerator seam (docs/CONVENTIONS.md, the GPU rule) and a parity test at a stated
  tolerance; the front at each point of the edge then advances at the flux that reaches it, which
  takes a tongue's supply off its flanks and weights a pool's edge by its distance from the mouths
  (the next entry). The diffusive delta's literature is to be read before it is built. 2026-10-28,
  TH1-3d.
- **A pool spreads what it is passed along its whole edge alike (TH1-3d, measured; not changed).**
  A pool starts again from every cell its members waited on at the same rate, as if the sediment
  passed to it reached every point of its edge alike, where Earth's shelves are fed most near the
  mouths that feed them; so what a coast's shut-in shelves pass on stands as a band of one cost
  round the pool's edge, an arc offset from the coast (seed 42's east coast at 1,024 rows), and where
  the crust is narrow the band runs beyond a margin's 259 km of it and counts in
  `OpenOceanShelfTest` and `ShelfLobeTest`. The topset's flux (the entry above) would weight the
  edge by its distance from the mouths. 2026-10-28, TH1-3d.
- **The foreset's own cost is not in a front's speed (TH1-3d, measured; not changed).** The fill
  charges each take what its foreset adds to the foreset already standing, the union of cones cast
  from the cells' middles. Put into the front's speed as well, as Parker's condition over the whole
  foreset asks, the increment read ahead of a front at a diagonal came out larger than ahead of one
  along a row (the cones of a staircase leave deeper hollows between them than those of a straight
  row), and the lobes came out octagons, flat along the rows and columns and cut at 45 degrees
  (seed 1066's south coast at 1,024 rows, rule 13). So a front's speed is its supply over the
  column still to build at a cell, its column less the foreset standing there, and a tongue's
  flanks shorten its shelf only through what they take from its supply. A measure of a cell's
  exposure that does not see the grid (cones cast from the cells' whole areas, or a distance field
  from the shelf's edge) would let the flanks into the speed. 2026-10-28, TH1-3d.
- **The site's world in the audit census, place by place (TH1-3e4, measured; not recorded).**
  `GeometryGuardAuditTest` reads the site's world as the site builds it since TH1-3e4. Its straight
  lake (lakes and lakes' open water, aligned side, 60.0 steps at (244, 879)), the filled plain's
  graded step down the grid's diagonal, is gone with the plain graded on the ground. Its other places
  on the TH1-3e4 branch, none traced and none yet recorded in `GeometryExpectations.at2048`, whose
  records predate TH1-3 and want the one re-record: isobath arcs of 13 cells' radius at (1806, 224)
  and (167, 743); a terrain contour's crease at (1841, 989), polar, for the per-row sweep; a scour
  basin's crease at (1193, 60), polar, for the per-row sweep (at (293, 931) on 05e2daab); floodplain
  deposits' crease at (234, 968), polar, for the per-row sweep; realm borders straight at (489, 982)
  and (735, 781) (on 05e2daab at (211, 986) and (456, 992), with an aligned side at (456, 992) the
  branch no longer has); plate boundaries straight at (856, 572), (888, 214) and (875, 559); and new
  on the branch, a lake's straight facet at (969, 978) near the south pole, the ice sheet's ground in
  an arc at (1871, 999), a biome edge's crease at (760, 738) and peoples' borders straight at (1210,
  152), (1090, 544) and (735, 781). 2026-10-30, TH1-3e4.
  **TH1-3e4b:** the lake's straight facet at (969, 978), and seed 42's lakes' open water crease at
  (1602, 979), were both B's (present at c2a1cfcc, before C): lakes the cone ponded on a frozen
  cratonic-sea plain against the ice sheet's edge, the facet the lake's side along the ice margin.
  Both are gone with the plain graded by its rivers' catchments. 2026-10-30, TH1-3e4b.
- **Seed 1234's river courses in a sheet arc near the south pole (TH1-3e4b, measured; not
  recorded).** The audit census's one new record on the coast, lake and river layers on the TH1-3e4b
  branch: river courses in an arc of 13.1 cells' radius on the sheet, 143 degrees, 0.24 cells rms, at
  (307, 1009), 87.4 S, present with the grading by catchments alone (0014b2a7), before the outlets'
  change. It lies on a plain (basin 370's) whose courses run along the parallels, as rivers on the
  polar plains do since TH1-3e4 (the longest ruled run on the plains, 140 steps, lies along row 1021
  on the same world); on the ground a circle on the sheet there is some twenty-two times taller than
  it is wide, a column 0.87 km across against a row's 19.6 km. Whether
  a course curving on the sheet this near a pole is the map's defect or the per-row sweep's is the
  owner's; the polar plains' courses along the parallels are the grading's (the entry on the rivers on
  the filled plains). 2026-10-30, TH1-3e4b.
  **TH1-3e4c: traced to the sheet's steps.** On 89e84ab7 the census of seed 1234's coast, lake and
  river layers at 1,024 rows reads the arc, 1@(307,1009)=143.1; with the plain's own courses routed on
  each row's steps (`config.groundSteps.atRow(row)` in `SedimentFill.Plains.coursesOver`, a trace not
  committed) and nothing else changed, it reads no violation in any of the six layers. The plain's
  courses route with the river stage's steps, `GroundSteps(cellHeightInCellWidths)`, the equator's on
  every row (`FlowRouting.flowDirections`), so at 87 degrees a step east reads 22 times its ground and
  the facet's fall is the sheet's: the arc is the sheet router's (the entry below), a routing chunk's.
  At the TH1-3e4c head the arc at (307, 1009) is gone, and the census finds another sheet arc on seed
  1234's river courses, 13.9 cells' radius and 181 degrees about (369, 1017), 88.8 S (at 4652caf5,
  before a plain's candidates stopped at other plains' cells, one of 14.2 cells about (626, 1007)):
  the same class near the pole, moving with every change to the plains. Not recorded. 2026-10-30,
  TH1-3e4c.
- **The rivers are routed on the sheet's steps at every row (TH1-3e4c, traced).** The river stage's
  facet routing (`FlowRouting.flowDirections`) and the plains' own courses (`SedimentFill.Plains`) take
  one `GroundSteps(cellHeightInCellWidths)` for the whole grid, whose step east is the equator's on
  every row; `GroundSteps.atRow` gives a row's own and is called only by tests. Near a pole a step
  east is a few kilometers of ground read as twenty, so a fall east-west reads many times too gentle
  and the facet takes the meridian unless the ground falls within a degree or two of east: at 87
  degrees 22 times. Seed 1234's sheet arc at 87.4 S (the entry above) goes when the plain's courses
  take each row's steps; the polar plains' long meridional runs (TH1-3e4c: 822 km due north at 84 S
  on seed 42, 841 km due south at 69 S on the site's world) are the same rule's likeliest. Routing on each row's steps moves every river on the
  map and every guard read off them; a routing chunk's. 2026-10-30, TH1-3e4c.
  **TH1-3e4d: the plains' interior fails its pooled bar on the polar bands.** With the plains graded
  by their channels, the drawn rivers through the plains' interiors hold a grid bearing over 136.98 km
  0.645 times a thousand km of their course within 30 degrees of the equator and 0.558 at 30 to 60
  (05e2daab 0.701 and 0.599, TH1-3e4c 1.303 and 1.311), but 1.854 at 60 to 75 and 1.682 at 75 to 90
  (05e2daab 1.546 and 1.237), so pooled 0.975 against 05e2daab's 0.842 (`FilledPlainCourseTest`
  fails; the longest interior run within 60 degrees, 387 km, passes its 394.1). The longest polar
  runs are meridians: 430 km due north at 81.8 S on seed 42, and four side by side at 75.3 S on the
  site's world. The router reads a plane's fall east-west over the equator's step, five times the
  ground's at 78 degrees, so the facet takes the meridian: likeliest this rule's, not traced here.
  Listed by the test, not held; the routing chunk's. The census finds one sheet arc on seed 59758's
  river courses, 12.6 cells' radius and 124 degrees about (301, 964), 79.6 S, which goes when the
  plains' courses take each row's steps (a trace, not committed): the same class. Not recorded.
  2026-10-30, TH1-3e4d.
  **TH1-3e4d's fix round: traced to the river stage's router, and held as a known failure.** With
  the plains' own courses routed on each row's steps the pooled rate read 0.928, still failing; with
  the river stage's router (`RiverStage.computeFlowDirections` into `FlowRouting.flowDirections`)
  given each row's steps instead it read 0.640, its polar bands 0.761 and 0.709, the longest run
  387.2 km and the bands within 60 degrees unchanged. Only tributaries' runs moved (726 to 337); the
  trunks' 191 to 194 did not. `FilledPlainCourseTest` now holds the interior within 60 degrees (its
  rate against 05e2daab's 0.6662 and its longest run against 394.1 km) and records the pooled rate as
  a known failure of the routing chunk's (0.983 against 0.8420 on the fix round's worlds), each
  clause run whatever the others find. 2026-10-30, TH1-3e4d.
  **R1 row steps: routed on each row's own steps, the polar bands are a river's; one low-latitude run
  and one coast record are open.** Every router of water reads `RowSteps` (`config.routingSteps`), the
  diagonal the great circle between its two rows, and the flats' potential is solved on the sphere.
  On the five worlds at 1,024 rows the interior's pooled rate reads 0.6141 (base 0.9828, bar 0.8420),
  60 to 75 degrees 0.7194 and 75 to 90 degrees 0.6341 (base 1.8388 and 1.6779, bars 1.546 and 1.237),
  within 30 degrees 0.6478 and 30 to 60 0.4754 (base 0.6605 and 0.5817, held), and the polar runs are
  no longer all meridians. Seed 1234's and 59758's courses carry no arc poleward of 60 degrees. Still
  failing: the longest interior run, 416.59 km due east from (1497, 385) at 22 N on seed 1234 (base
  387.24 within 60 degrees, bar 394.1), and the census's seed 42 coast crease, which moved from
  (870, 29) to (876, 32), 84.6 N, with a new one on the plain coast at (873, 30). Neither is
  recorded; both wait on the owner. 2026-10-31, R1 row steps.
- **A narrow channel on seed 99 stays deep: its sag's shore is long and deep, and the sag is built
  out from all of it (TH1-3d A, traced at TH1-3e3; the law changed at TH1-3e4, the channel not).** The
  channel stands one or two cells wide at rows 469 to 501, columns 1,036 to 1,046 at 1,024 rows, 210 to
  296 m deep, in a cratonic sag (15,814 cells) owed 1.42e7 cell-meters of grain against room for
  1.30e8. Until TH1-3e4 an underfilled sag's plain was lowered until what lay under it was what it was
  owed, so its deepest ground filled first wherever it lay. Since TH1-3e4 it is built out from its land
  (`SedimentFill.buildOutFromTheLand`): within a front the plain's surface, beyond it a delta's
  one-degree foreset hung from each cell's surface. This sag cannot even fill its shore: 2,440 of its
  cells touch land, its sea is 540 m deep on the mean within 25 km of the land and 1,200 m at 25 to 50
  km, so its front stands 60 km inside the land and its foreset passes a kilometer under the plain at
  the shore. The channel's floor stands above the foreset and takes nothing, while sea 50 to 200 km out
  and 2.4 to 3.8 km deep takes 840 to 900 m on the mean (the deepest ground, 6,852 m down, 4,069 m).
  The shore is a source along its whole length, a controlled approximation: the grain reaches it at the
  rivers' mouths and builds deltas as lobes there, each topset at the sea's level and its foreset
  ahead of it, so a channel beside a mouth fills and one between mouths does not. A source weighted by
  each mouth's delivery would build those lobes (`rateIntoBasin` is summed per sag, though the cell
  where each cell's water enters the sag is the one `SedimentFill.sinkOf` walks to); it is a change of
  law for its own review, as is
  passing grain beyond the foreset's toe as bottomsets and turbidites, which the law leaves out.
  2026-10-30, TH1-3e4.
- **The sediment's books are kept in meters of grain on a cell, not in volume (TH1-3e4, measured;
  the sweep's).** `SedimentFill` sums the rounds' delivery, the basins' and margins' kept and passed
  grain and the ground's readback as thickness over cells without each cell's area, so a polar cell
  counts as much as an equatorial one and grain moved between latitudes changes the volume while the
  books still close (`SedimentBooksTest` holds them to a part in a million). TH1-3e4 moved grain: on
  land its basins' fill fell 15.9% in cell-meters and 5.0% in volume on the site's world (5.06e8 to
  4.26e8 cell-meters, 1.008e8 to 0.957e8 km3), 17.1% and 8.4% on seed 42, 11.8% and 10.5% on seed 99,
  16.5% and 12.2% on seed 1234 and 1.9% and 1.9% on seed 7 at 1,024 rows, and on seed 1066 it fell 4.0%
  in cell-meters while its volume rose 0.7%: on the site's world and seed 42 the plains gave back far
  more at high latitude than low. The books want each cell's ground. 2026-10-30, TH1-3e4.
- **The plains' grading takes up to six passes of its eight (TH1-3e4, measured).** On the six worlds
  at 1,024 rows every plain comes to rest inside the cap (`FilledPlainGradingTest`), most in one pass
  or two, a handful in three to five, and one plain each on seeds 1234 and 99 in six and five: a
  valley the plain claims joins two parts of it, the surface beyond falls, and a backfilled cell it no
  longer stands over is given back. A cell given back is never claimed again, so a plain cannot
  cycle; a cover and surface found together in one march, each valley cell admitted as the front
  reaches it, would need no passes. 2026-10-30, TH1-3e4.
  **TH1-3e4b: the first grading reaches the cap on four worlds.** Graded by the floor's catchments,
  one plain on each of seeds 7, 42, 99 and 1234 (basins 796, 312, 947 and 584 at 1,024 rows, 1,310 to
  26,685 cells) does not come to rest in eight passes: each pass claims more of the valleys above it,
  their floors under a surface that rises at their trunks' gentle grade (seed 7's basin 796 grew from
  27,377 to 44,315 cells over seven passes), and the second grading, by the plain's own courses, gives
  most of that back and rests in three to five (to 25,787). `FilledPlainGradingTest` fails on it. The
  cover and surface found together in one march is the proposal above. 2026-10-30, TH1-3e4b.
  **TH1-3e4c: gone.** Each grading decides a plain's cover and surface in one march that admits each
  candidate as it settles (`FastMarchingDistance.OverCells.grow`), so there is no pass to cap; the
  corner pieces still grow after it, up to 162 piece marches a plain on seed 1234 (most plains two to
  eight). `FilledPlainGradingTest` records one march a grading. 2026-10-30, TH1-3e4c.
- **The belt dilutes a trunk's catchment by a cell's width over its own (TH1-3e4b, measured; rule
  14).** A plain's grades are set by each cell's catchment spread across a 30 km Gaussian belt
  (`GroundGaussian` in `SedimentFill.Plains`), a mean, so a trunk one cell wide keeps about a cell's
  width over the belt's, `w / (sqrt(2 pi) sigma)`, a quarter at 1,024 rows, of its catchment at its
  own cell, and the interfluves beside it borrow the rest. Its trunks grade at a median 0.131 m/km over
  10^5 km2 where the law gives 0.045 to 0.126 for their catchments, and the courses' slope against
  catchment flattens to -0.25 from the law's -0.45. The share depends on the cell's width, so the same
  river grades steeper on a finer grid. A belt that gives each cell the largest catchment whose belt
  reaches it, weighted by the Gaussian (a dilation, not a mean), would keep a trunk's catchment whole
  on any grid. 2026-10-30, TH1-3e4b.
  **TH1-3e4c: gone.** The belt is the largest catchment around a cell discounted by e every 30 km
  (`ChannelBelt`); a one-cell trunk keeps its own catchment at its axis at 512 and 1,024 rows
  (`ChannelBeltTest`, the Gaussian 0.52 and 0.26). The trunks over 10^5 km2 grade at 1.000 of the law
  on the median over six worlds and the self-graded reaches' slope is -0.421 (`FilledPlainRiversTest`).
  2026-10-30, TH1-3e4c.
- **The plains' belt spreading has no card path (TH1-3e4b, recorded).** The grading's flood and its
  marches are serial by construction; the Gaussian that spreads each catchment across its belt is a
  per-cell pass over the grid once a laying and over each plain's cells for its second grading, on the
  processor, and the sea stage has no accelerator to put it behind. 2026-10-30, TH1-3e4b.
  **TH1-3e4c:** the belt is now a fast march, serial by construction like the grading's own, so it
  wants no card path; nothing of the plains' grading is a per-cell pass any more. 2026-10-30, TH1-3e4c.
- **A plain's one-cell valleys on the diagonal are graded across their corners (TH1-3e4, measured).**
  The plain's march steps across sides, so a backfilled valley one cell wide down a diagonal is joined
  to the plain only at corners, and each of its cells takes its surface from the lowest neighbor with
  one plus the gradient over the ground between them: 4,600 to 7,900 cells a world at 1,024 rows,
  left out of the step guard. Their surface is the claim's own eight-neighbor chain, the grading
  TH1-3e4 replaced, over a cell's width. 2026-10-30, TH1-3e4.
- **The outlets' 2% is kept, not derived (TH1-3e4, recorded).** `GlaciationConfig.outletCatchment`
  is now a share of the exit's own body's sheet. Earth's statistic would be the smallest share among
  the largest individual catchments that together drain half a sheet's grounded area, from Mouginot
  and others' 260 Greenland basins (PNAS 116, 2019) and Rignot and others' Antarctic ones (PNAS 116,
  2019); neither was had as text at TH1-3e4 (the Greenland basins' attribute table refused the
  download, and the Antarctic one was not reached), and Zwally and others' drainage systems (2012)
  each hold several outlets, so do not calibrate one glacier. 2026-10-30, TH1-3e4.
  **TH1-3e4b:** the bar is now never under 10,000 km2, Earth's trough-cutting outlets' least, which
  binds on sheets under 500,000 km2; the 2% is still kept, not derived. 2026-10-30, TH1-3e4b.
- **Large sheets cut fewer outlets than Earth's (TH1-3e4b, measured).** Since TH1-3e4b only a frozen
  body whose sheet regime covers 50,000 km2 is a sheet with outlets, and an outlet drains its share of
  that sheet and at least 10,000 km2 (`GlaciationStage.SMALLEST_OUTLET_CATCHMENT_SQUARE_KM`): over the
  six worlds at 1,024 rows the outlets went from TH1-3e4's 447 to 41 (05e2daab: 9) and their trough
  cells from 3,314 to 236 (33). The largest bodies cut few: seed 42's 4.06 million km2 of sheet two
  (its largest exit 135,890 km2), the site's 7.35 million seven, seed 1066's 10.3 million one, where
  Antarctica's 12 million km2 have 22 glacier systems over 100,000 km2 (Rignot and others, PNAS 116,
  2019, table 1). The sheets' surface flow leaves by thousands of exits (6,069 on seed 42's largest),
  each a small share, so the discharge Earth's sheets funnel into a few ice streams is spread round
  the rim; the ice flow's convergence is the later ice-flow chunk's. Greenland's count of basins over
  10,000 or 25,000 km2 would want Mouginot and others' basin polygons (a 4 MB binary shapefile; their
  attribute table holds no area), not downloaded. 2026-10-30, TH1-3e4b.
- **Rule 13's census since TH1-3 (TH1-3c, looked at; not fixed).** `GeometryGuardTest` at 512 rows
  has not been re-recorded since TH1-3. Against 143d2bf1's census TH1-3c carries eight violations
  with no record: seven of the eleven TH1-3b added (four of those are gone: seed 1234's coast as
  drawn by the south pole, its ice as drawn, its ice surface's crease, seed 99's square corners)
  and one new, seed 42's ice surface arc. Six lie within twelve degrees of the north pole (rows 2 to
  32 of 512): seed 42's arcs in its ice surface (radius 18.6 cells, 122 degrees, at (839, 30)) and
  its terrain contours (14.5 cells, 147 degrees, at (801, 32)) are the round edge of its polar ice
  dome and the bed pressed under it (one Vialov dome a body, the ice's own entry above); seed 7's
  floodplain deposits (73, 2), ice occupancy (97, 4) and isobaths (349, 22) and seed 1234's isobaths
  (633, 3) crease or run along the rows where the history's lines do. Seed 1234's biome edge runs
  62 steps along a row at 64 S (939, 437), a climate band on flat ground at one latitude, as on the
  site world's plain (TH1-3b); seed 7's coast runs east-west 1.54 times as often as at other
  bearings. None comes from code TH1-3c changed; the flat filled plains (TH1-3) are the likeliest
  cause of the biome edge and of seed 7's coasts, not traced. 2026-10-28, TH1-3c. **At TH1-3d** the
  guard reads a world on the globe (the entry below): six of the eight are gone and two remain, each
  with its cause. Seed 7's coast reads 1.07 times as often east-west as its neighbors (1.54 before):
  the projection alone, since a row near a pole is `cos(latitude)` of the equator's ground; the
  clause is insufficient again (313 blocks of the 458 it needs). Seed 7's floodplain deposits'
  crease (73, 2), ice occupancy's side (97, 4, 129 steps along a row at 89 N) and isobaths' crease
  (349, 22), and seed 1234's isobaths' crease (633, 3): rows within three to eight degrees of a pole,
  where a run of many cells is little ground; all clean. Seed 1234's biome edge (939, 437), 62 steps
  along a row at 64 S, is 27 of the equator's steps on the ground against the smooth bar of 61:
  clean, and its cause is the climate's, the entries "The fronts along a row after the circulation by
  longitude" and "The desert and the dry belt are ruled along rows by two latitude-only fields".
  Seed 42's two arcs remain as the sheet's arcs only (the ice surface's 14.3 cells' radius over 126
  degrees at (800, 32), the contours' 14.6 over 127 at (801, 33); their ground arcs are gone): the
  polar dome round on the grid, "The pipeline's distances are the sheet's near a pole" below. Two
  creases are new under the frame on seed 42, each a line turning back on itself through 180
  degrees within ten degrees of a pole: the terrain contours' at (318, 26), 6.62 against the bar
  of 6.15, and the scour basins' at (950, 489), 6.43. Not traced; the likeliest cause is that a cut
  a few columns wide there is narrower on the ground than the simplification's tolerance (a column
  at 82 degrees is 5.4 km against 43 km), so its two sides read as one line doubling back.
  2026-10-28, TH1-3d.
- **Rule 13 reads a world on the globe (TH1-3d, a fix to the measurement).** The geometry guard's
  frame (`GridFrame`) held one cell width for every row, so near a pole an outline natural on the
  ground read `1 / cos(latitude)` times as wide as it is, 3.9 times at 75 degrees, its edges running
  along the rows. Every length, bearing and shape the detectors read is now the ground's: a map
  kilometer east scaled by the cosine of its latitude, a run straightened and a ring or an arc
  fitted on the plane tangent at its middle (stereographic, which keeps angles and circles), the
  grid's diagonal set at its latitude's bearing; what is the sheet's question stays on the sheet
  (whether a vertex lies on a row, the arcs fitted in cells, the combs). The units the bars are in
  stay the equator's, where the natural controls are drawn. `GeometryControlTest` draws sixteen
  natural islands on the ground at 75 degrees north and south: read flat they are flagged (a
  straight run of 65.1 cell widths along a row against the bar of 51.3) and on the globe nothing
  flags them, while a rectangle stamped in cells there is still caught by its square corners. The
  census at 512 rows: 68 violations at TH1-3c, 5 with the frame (64 gone, one new); every world
  needs its census re-recorded. 2026-10-28, TH1-3d.
- **The pipeline's distances are the sheet's near a pole (TH1-3d, recorded; the globe's work).**
  `JumpFloodDistance` and `FastMarchingDistance` take one cell width for every row, and their
  callers measure with them on the sheet: `IceSheet.nearestMarginKm`, whose KDoc says "on the
  ground", `SedimentFill`'s margin ages and its fronts, `PlateStage`'s distances, `GlaciationStage`'s
  distance to the ice. So seed 42's polar ice dome at 512 rows, one Vialov profile on its distance
  to the margin, is round on the grid about (800, 32) and 5.4 times as tall as wide on the ground at
  79 degrees north, and the census's sheet arcs in its ice surface and the contours beside it are
  that circle (`GeometryFindings.DISTANCES_ON_THE_SHEET_AT_THE_POLES`, beside the history's lines at
  the poles). The ice's entry "The ice after C1b2" noted the same of the sheets' reach. A distance on
  the globe needs each row's own cell width in the flood and the march, which is the globe's work
  and not a guard's. 2026-10-28, TH1-3d. **At TH1-3e1** the floods and the marches measure the great
  circle and cross the poles (`GroundFrame`), and every caller above reads them on the ground. Seed
  42's polar dome follows its outline on the ground, no longer a starburst about the pole, and the
  census at 512 rows finds no arc in its ice surface or contours. What the polar ice now shows is
  recorded below ("The polar ice after TH1-3e1"). 2026-10-29, TH1-3e1.
- **The polar ice after TH1-3e1 (TH1-3e1, measured; the bending's and the guard's, not traced
  further).** With the distances on the ground the polar sheets' divides are their ground's, and
  their domes about half as thick (seed 42's north 4,041 to 2,328 m, the site world's south 5,086 to
  3,308). Lake cells on the ice moved from 466 to 769 over the standard four, 1066 and the site
  world at 1,024 rows: seed 42's fell from 141 to 84 (135 to 48 within four degrees of the pole),
  1066's rose from 301 to 563 and the site's from 0 to 122, by the poles. The hollow the bend
  presses there where the flexure mirrors the load across the map's edge is the bending's (TH1-3e
  part E2), and this was measured before it. Seen at the poles, on the azimuthal plane about each:
  seed 42's dome shows a faint ring about the north pole some 14 rows out, a function of the row
  alone, which no distance draws and the mirrored bend does; and the site world's southern dome
  carries ice divides as long straight creases where two margins far apart meet, the envelope's
  bisector, a great circle. The census at 512 rows: three violations on seed 42, the scour basins'
  crease at (944, 507), 6.43, and the biome edge at (290, 250), both standing on the base, and a
  new floodplain deposits' crease at (774, 476), 6.79, a 180 degree turn at 77.5 S, the polar slots'
  family (the crease routing the guard is to get). 2026-10-29, TH1-3e1.
- **The per-row conversions TH1-3e1 met and left for the sweep (TH1-3e1, recorded; the sweep's).**
  The distances are the ground's; these reaches, spans and areas, read beside them, are still the
  equator's cell at every row: `IceSheet`'s `cellSpanKm` (the side of a cell's area on the sheet,
  `1 / sqrt(cos(latitude))` times the cell's own on the ground), the shelves' foreset
  (`SedimentFill.ForesetReach`, a disc of cells at the equator's width, so a wedge on the ground near
  a pole), and the scour's score blur (`GlaciationStage.scour`, a square window of `SCORE_BLUR`
  cells, which is rule 13's thresholded square as well as the sheet's width). `GroundSteps.atRow`
  gives a row's own steps and nothing adopts it yet. 2026-10-29, TH1-3e1.
- **The scour basins near the poles are slivers down the meridians (TH1-3e3, traced; the glaciation
  stage's).** At aa45f552, 512 rows, seed 42's largest scour basins within 8 degrees of a pole run 8
  or 9 rows north to south and 15 or 16 columns east to west: 313 to 352 km down a meridian and 23 to
  50 km across it on the ground (basin 17, 61 cells, rows 2 to 10 and columns 672 to 686, 352 by 23
  km), and seed 7's likewise (basin 2, rows 12 to 18 and columns 1014 to 1022, 274 by 33 km). On 9745016a seed 42's
  largest was 18 rows by 9 columns at 87 to 89 S, 700 km by about 15, the scour basins' crease at
  (944, 507), 6.43. Three causes in `GlaciationStage.scour`, all counted on the sheet: the score's
  noise lattice (`GroundLattice`) advances by columns, so its features near a pole are `1 / cos(lat)`
  narrower on the ground east to west than north to south; the hollowness window (`meanRadius`) and
  the score's blur (`SCORE_BLUR`) are squares of cells, reaching as many columns as rows, a few
  kilometers of ground east to west against tens or hundreds north to south; and the basins' area
  bounds (`minBasinCells`, `maxBasinCells`) are counts of the equator's cells. The two windows are
  radii counted in cells and go onto each row's ground width (`GroundFrame.eastWestStepKm`) with the
  ice flow's rewrite; the lattice wants a noise read on the sphere, and the areas are the sweep's.
  None reaches the census's bars at 512 rows today, so the census does not flag them; the slots are
  shorter than the 674 km arm a hairpin needs to reach the crease bar. 2026-10-29, TH1-3e3.
- **A biome edge along the parallel where the cell's summer changes calendar half (TH1-3e3, traced;
  the climate's, for the owner's decision).** Seed 42's biome edge at (290, 250), 68.0 steps along
  a row against the smooth class's 61.0, is the parallel between rows 249 and 250 (1.9 N): north of
  it savanna and monsoon forest, south of it tropical seasonal forest, along all 61 columns probed
  (260 to 320), where the rainfall is continuous across the line (1,199 and 1,218 mm, the July
  half 2.2 times the January half on both sides). `ClimateStage.localSummerIsJulyHalf` takes a cell's
  summer as whichever calendar half is warmer, and the halves' temperatures differ by
  `seasonalTemperature`'s departures, functions of the latitude blended by the marine share only; the
  July-less-January sign flips between rows 248 and 249 along all 61 columns (the half-years' own
  temperatures are not in the result; the biome flips a row further south), so the cell's summer
  half, and with it `classify`'s summer and winter shares, invert along a parallel. The edge is the classifier's
  discontinuity, not the climate's: the summer share goes from 2.2 to 0.45 between two rows of the
  same rain. A seasonality read from the wetter and drier halves rather than the warmer and cooler
  would remove it, and moves every world's tropics. 2026-10-29, TH1-3e3.
- **The guard's hairpins: what the sheet can read of them (TH1-3e3, recorded; the guard's).** A
  hairpin is read on the sheet (`Hairpins`) by its walls' stretches along a grid line and by a width
  held in columns that the ground would have moved. The held width reads only across the columns: a
  trough running east and west is as many rows wide on the ground at every latitude, so a trench
  stepped a row every few columns is told from a natural one only where its walls lie on the
  lattice. And a slot of constant columns that runs from a pole until its walls are more than the
  tolerance apart is a wedge on the ground, not a hairpin, and stays with the crease reading: seed
  42's floodplain deposits carry a 176 degree crease of 6.10 at (671, 508), 89 S, under the bar of
  6.15 by 0.05, in that family. 2026-10-29, TH1-3e3.
- **The ice's flow readers left for the sweep (TH1-3e3, recorded; the sweep's).** The flow is the
  ground's and so are the refill, the outlets' discharge and the scour's streamlines, and since
  TH1-3e4 the frozen bodies (`GlaciationStage.frozenFields`, across the poles); these readers beside
  them are not: the outlets' trough walks `carving.runOutCells` steps down the bed's network, a walk limit
  in cells; `IceSheetTest.lineationAgainstFlow` reads its gradient in cells and skips rows 0 and
  last (reported only); the scour's hummock and basin lattices advance by columns, so their
  features near a pole are narrow east to west on the ground (with the scour's windows, the entry
  above on the polar basins). 2026-10-29, TH1-3e3.
- **Only the ice's floods take the card (TH1-3e1, recorded).** `DistanceAccelerator` floods the
  ground on the card and the ice sheet's device carries it, so the glaciation stage's two margin
  floods run there when the reader chose the card. The other floods (the climate's distance to
  water, the plates' boundary, terrane and craton distances, the margin ages, the flexure's fade,
  the basins' windows) are called from stages that do not suspend and are handed no device; the
  plain flood is 0.78 s at 1,024 rows on two cores (`JumpFloodDistanceTest`'s cost report). Handing
  them the seam is plumbing through the engine and the platform. 2026-10-29, TH1-3e1.
- **Active margins' shelves stand as wide as passive ones (TH1-3c, measured; the direction held in
  `ContinentalMarginTest`).** The four's active margins' shelves now average 100 to 133 km and their
  passive ones 103 to 160, 1.00 to 1.20 times as wide by world (TH1-3b wider on all four; Earth 2.8
  by Harris and others, 3.7 to 4.2 through the margin instrument). An active coast's short steep
  rivers bring much sediment, and each mouth's front now builds out off its own coast at the delta's
  rate, where the cheapest room used to carry it elsewhere. Earth's active shelves stay narrow
  because their forearcs subside and erode and their sediment bypasses the shelf down canyons to the
  trench; the fill has the trench take only what reaches it. 2026-10-28, TH1-3c.
- **The history leaves stray points of ocean floor inside the continents (TH1-3c, measured; not
  changed).** Every world's crust map holds 83 to 153 pieces of ocean floor besides the world
  ocean's, most of them under 30,000 km2 (one to five of the history's 80 km points; seed 42: 104
  under 10,000 km2, 38 under 30,000), each on the plate stage's ground a round hole 3 to 5 km deep
  (the probe's `trapped`). The fill now takes those a sag's sea floods as the sag's own; those on
  dry land are closed basins the fill fills from their catchment; but the crust map's round dips
  are themselves rule 13's circles, and they come from the history's closing oceans, whose last
  points the slab does not take. 2026-10-28, TH1-3c.
- **The stand's laying jitters by a few meters (TH1-3c, measured; bracketed).** The sediment a
  margin receives is the rate its river brings times the age of the sea cell it reaches, rift age or
  the ocean floor's beside it, so a mouth that moves by a cell as the stand moves can change its
  margin's age many times over; on seed 42 at 512 rows the stand swung between two levels 9 to 11 m
  apart from laying to laying. A full cratonic sea's overflow now leaves along the whole of its
  join with the margins' sea, not at its first cell, and the stand is found by bracketing
  (`SeaLevelStage.layAndCut`). A margin's age read off its coast rather than off one cell would
  take the jitter itself. 2026-10-28, TH1-3c.
- **Earth's widest shelves are flooded platforms (TH1-3c, measured; not changed).** On ETOPO5 at 512
  rows 0.41 of Earth's shelf area within 60 degrees of the equator lies in shelves wider than 300
  km (its continents 0.10, Africa, to 0.54, Asia), the Siberian, Sunda, Patagonian and North Sea
  shelves, continental crust under the sea for hundreds of kilometers. The worlds' shelves now
  read Earth's at the median and in the narrow share and sit inside Earth's continents in the upper
  tail, at its low end (0.14 to 0.35 of their shelf in shelves wider than 300 km; the coast's 90th
  percentile 196 to 306 km against Earth's continents' 166 to 692): their crust is drier than
  Earth's (`DrownedCrustTest`), the back-arcs' heat first among the causes, and a platform kept dry
  is no shelf. Earth drawn through the Natural style at 1,024 rows shows its wide shelves wide, so
  the palette is not what read narrow. Two guards TH1-3b passed counted the ridges' platforms as
  the continents' drowned rim and fall back now the margins keep their sediment: `HypsometryTest`'s
  water under 500 m, 0.152 of the land's area against Earth's 0.250 +- 0.057 (TH1-3b 0.199, armed;
  recorded again), and `DrownedCrustTest`'s crust under 0 to 200 m, 0.093 against 0.124 +- 0.023
  (TH1-3b 0.124). 2026-10-28, TH1-3c.
- **A rift lake eight Tanganyikas across on seed 1234 (TH1-3b, measured; recorded in
  `ExtendedProvinceTest`).** At 1,024 rows seed 1234 holds a lake of 1,008 cells, about 256,000 km2,
  in a rift still opening (its rift age nil, its crust wholly stretched), with five islets; Earth's
  largest rift lakes are 32,900 km2 (Tanganyika) and 31,500 (Baikal). A basin its sediment does not
  fill is now filled flat from its floor and keeps its own shore, where TH1-3 lowered a plain from
  the outlet and left the water a disc around it, and a basin as young as an active rift is owed
  little. The lake's level is its spill, so the flat fill is right for it; what is not Earth's is a
  rift basin 800 by 600 km whose floor stood that far under its spill. 2026-10-28, TH1-3b.
- **Fewer young ranges stand behind seed 42's advancing margins (TH1-3b, measured; not held).**
  `MountainRangesTest`'s share fell from 0.650 to 0.548 pooled, seed 42 from 0.569 (346 of 608
  points at 512 rows) to 0.380 (231), the other three within a hundredth. Apportioned on seed 42:
  TH1-3's code with TH1-3b's trench alone reads 0.510 (310 points) with its sea 71 m higher; TH1-3b
  with its water lowered until its shoreline stands where TH1-3's did reads 0.451 (274); so of the
  115 points lost the trench takes about 36, the sea's rise from the quiet land's sediment about 43,
  and the rest of the change about 36, not separated. The ranges there stand about the threshold
  (TH1-2c's finding), so any rise of the sea against the land takes some. 2026-10-28, TH1-3b.
  **TH1-3c, all 115 accounted for:** read against the datum the land floats at (the isostatic datum
  moved by the erosion stage's even sinking, read on the far ocean floor), seed 42's margins carry a
  young range at 370 of 608 points on 143d2bf1 and 384 on 6d12122b, and the plate stage's relief at
  588 and 589: the ranges did not fall. All 115 points, the trench's 36 and the unseparated 36
  among them, are the sea standing 176 m higher against the land (-287 to -111 m from the datum);
  the trench's share was its own water's rise of 71 m. The clause now reads the ranges against the
  floating datum, Earth's rule (`RangeInstrument.heightAboveFloatingDatum`): 0.715 pooled on
  143d2bf1 and 0.726 on 6d12122b, still under the bar 0.834 (Earth 0.921), recorded as before. 2026-10-28, TH1-3c.
- **The erosion stage sinks the ocean floor by 300 to 400 m (TH1-3b, measured; the water's place
  against the datum).** Between the plate stage and the eroded ground the ocean floor more than 500 km
  from any crust drops 387 m on seed 42 at 512 rows (381 on 7, 294 on 1234, 337 on 99), with no
  erosion on it: the rounds take rock off the land, the flexure answers with its mean removed
  (`Isostasy.Flexure`), so the planet's surface sinks evenly by the mean of the load, and the
  sediment `SedimentFill` lays back on the margins floats on Airy's columns with no answering rise.
  An even shift moves the sea with the ground and leaves the coast where it was, so it does not change
  how much crust is dry; it is what `IsostasyTest`'s shoreline clause reads. With the margins' and
  the quiet land's sediment the sea now stands -323 to +115 m from the datum on the standard four at
  512 rows (TH1-3: -287 to -487 on 42 and 7). 2026-10-27, TH1-3b.

- **The sediment's supply is the land's surface uplift, not its rock uplift (TH1-3, measured; not
  changed; the quiet craton's part done at TH1-3b).** `SedimentFill` scales the rounds' delivery to the
  land's `upliftRateMmPerYear`, which is Airy's freeboard of the crust the belts add, about a seventh
  of the thickening rate. A landscape in steady state sheds its rock uplift, which is the thickening
  itself, so the physics asks for about seven times the supply; but at the freeboard rate the
  margins of seeds 7 and 42 at 512 rows already keep 1.7e8 to 2.3e8 km3 of grain, of the order of
  all Earth's marine sediment (GlobSed's 3.37e8 km3, pores included), so the thickening rate would
  build margins several times Earth's. Neither is
  right alone: the history's thickening may run fast, and the steady state's balance is a long-run
  one the twelve rounds' transient (thirty times the uplift on seed 7 at 256 rows) is far from.
  And a world with no active belt sheds almost nothing: seed 22 at 512 rows supplies 6.5e4 km3 a
  million years against 1.5e6 to 3.5e6 on the others, so its cratons' sags stay half filled as
  shallow seas, 21 million km2 of water under 200 m on wholly continental crust (interior water
  0.046 of its crust), where a craton with no belt on it still wears down. A craton's own
  denudation, with the isostatic rebound that sustains it, is the missing supply, and wants a
  measured rate before it is built. 2026-10-26, TH1-3. **TH1-3b:** every cell of land outside a basin
  now sheds bare rock's mean, 12 m/Myr (Portenga and Bierman 2011, 450 outcrops), besides; seeds 21,
  25, 2 and 22 at 512 rows go from 6.6e5, 1.6e5, 7.4e4 and 7.0e4 km3 a million years to 1.8e6 to 2.2e6,
  seed 42 from 2.5e6 to 4.9e6, and the low-supply worlds' cratonic seas fill. 2026-10-27, TH1-3b.
- **The interior water at 256 rows is not the interior water at 512 (TH1-3, measured; untraced).**
  Over the thirty calibration seeds the assembled worlds' shallow interior water read 0.055 of
  their crust on the median at 256 rows and 0.0095 at 512; seed 8 alone 0.090 against 0.009, while
  seeds 21 and 22 read alike at both (0.118 and 0.120, 0.055 and 0.046). The filled plains rise
  7 m a cell at 256 rows and 3.7 at 512, and the stand is relaid until it settles within that, so
  the plains' outlets are one suspect; the rounds' delivery at the coarser grid is another.
  `SeaByPhaseTest` reads 512. 2026-10-27, TH1-3.
- **The margins stand narrower and steeper than Earth's continents' (TH1-3, measured; recorded in
  `ContinentalMarginTest`).** At 512 rows, on the standard four, the shelf's median width is
  Earth's (94 km on the four's median, Earth's six continents read on ETOPO5 at the same grid 78 to
  161), but its share narrower than 40 km is just past the narrow end (0.30 against 0.027 to
  0.288), and the slope from 200 to 3,000 m reads 1.99 degrees against Earth's 0.27 to 1.58 (0.88
  whole). The profiles show where: Earth's passive
  margins deepen 185, 784, 1,473 and 2,034 m on the mean over their first four 50 km bands from the
  coast and the worlds' about twice as fast (seed 42: 425, 1,689, 2,738, 3,260); Earth's active
  margins 486, 1,760, 2,860, 3,340 and the worlds' 527, 2,093, 4,129, 5,405. Where little sediment
  comes the basement itself is the margin, and the crust's edge falls from the continent's column
  to the ocean floor's over the crust map's mixing width, a cell or two, where a rifted margin
  thins over Watts's 300 km; the low supply (the entry above) leaves more of it bare. The slope's
  own gradient (Pratson and Haxby's 1.9 degrees over Harris and others' 45.7 km) is not the cause:
  laid out to the slope's width rather than to the crust's edge, the reading moved by a fifth of a
  degree, steeper, while the shelf's median widened from 71 to 94 km and the rise came to Earth's.
  2026-10-27, TH1-3. **TH1-3b:** the margins stand high because the back-arcs' heat lifts them (the
  entry at the top), and the quiet land's sediment widened the shelves: the narrow share is 0.213
  on the four's median and armed, the shelf's median 99 km. The slope reads 1.89 degrees. Read like
  for like, Pratson and Haxby's regional 1.9 degrees spans the slope's own 45.7 km, about a cell at
  512 rows, so the grid carries it as measured; a front with Earth's rise beyond it (the slope's
  foot at 1,645 m, then 1 in 125) reads 0.75 degrees through this instrument, inside Earth's
  continents. The worlds read 1.80 to 1.90 on the coasts with the margins' sediment within two
  cells and 1.67 to 1.95 on those without (seed 42: 1.90 and 1.89), so the imposed gradient is not
  what reads steep: the passive profiles deepen 299, 1,228, 2,344 and 2,983 m over their first four
  50 km bands on seed 42 against Earth's 185, 784, 1,473 and 2,034, the rise Earth builds as a
  turbidite apron hundreds of kilometers wide is not built here, and the 3,000 m isobath stands a
  cell or two past the slope's foot. 2026-10-27, TH1-3b.
- **The filled plains are smooth (TH1-3, seen and measured; graded along their own drainage at
  TH1-3b).**
  A basin its sediment fills is laid as a plain rising from its outlet at 0.095 m/km, a few meters
  a cell, with no relief of its own. On the renders the plains are featureless, and on seed 42's
  south-western plain a river runs straight down the plain's gradient from where it enters to the
  outlet; Earth's filled plains carry their rivers along the sag's axis, where it still subsides
  most, and their surfaces carry channel belts, levees and old courses. On cold ground the ice lays
  more till on flat country than it did: seed 718106's flat frozen country at 1,024 rows is 150,027
  cells (52,317 when the clause was set), and the till on it 1.46% against the clause's 1% (1.30%
  at 512, 2.16% at 0.6 of Earth's water), each moraine on a plain a line of the lattice (rule 13);
  how much of it lies on the filled plains is not traced. The plain wants the sag's own
  subsidence along its axis, or a surface measured on Earth's plains at this grid. 2026-10-27, TH1-3.
  **TH1-3b:** a plain's surface is now its drainage drawn on its own floor, lowest first, and graded
  from the outlet at the plains' rise over the network's sinuosity, backfilling the mouths of the
  valleys that drain onto it (`SedimentFill.Plains`); seed 42's ruled river is gone, the lace of
  lakes around the plains went with the dams, and the ice's edge on the site's northern plain bends
  with the plain's drainage. Where a plain's floor is featureless its tree is too, and its rivers run
  long and smooth. The till was not the plains': the iced and the bare worlds lay the same sediment,
  since it is laid before the ice, and on TH1-3's worlds none of the cells read as till lay on fill.
  It was the guard's bed, which subtracted ice the stage made on the plain cut of the eroded height
  rather than on the engine's sea with the sediment in it (`sheetThicknessMetres`); the cells it
  raised stood 245 to 360 m above the bare world's, an ice sheet's thickness and not a moraine's.
  Read on the world's own ice the till is nil at Earth's water and 0.11% at 0.6 of it, and
  `GlaciationLatticeTest` arms it. 2026-10-27, TH1-3b.
  **TH1-3e4:** the surface is now the outlet's level and the plains' gradient times the distance on
  the ground walked inside the plain (`SedimentFill.Plains`), so no two neighbors on a plain differ by
  more than the gradient over the ground between them (`FilledPlainGradingTest`); on 05e2daab a
  quarter to a third of the side pairs did, the site's by 117 m across its straight lake. The plain has no
  relief of its own at all now, and its rivers rule (the entry below). 2026-10-30, TH1-3e4.
- **The rivers on the filled plains run straight more often than elsewhere (TH1-3b, measured;
  recorded in `FilledPlainCourseTest`).** Counted on the standard four and the site's world at
  1,024 rows, a course holds one bearing for seven steps 8.99 times per thousand cells on the filled
  plains and 5.90 elsewhere (TH1-3: 10.17 against 7.10, the same ratio near one and a half). Seed
  42's ruled river across its southern plain is gone with the graded plain, but the plain's
  surface is graded along a drainage tree that a priority flood draws over the floor one of eight
  neighbors at a time, so where the floor is nearly flat the tree's paths, and the surface's fall
  along them, can hold a grid bearing for many cells, and the facet routing follows the fall. That
  cause is the likeliest and is not measured apart. A plain's own channel belts and levees, which
  Earth's carry and these do not, are what turn Earth's rivers there. 2026-10-27, TH1-3b.
  **TH1-3e4: the graded plain rules its rivers, and rule 13 fails on it.** Graded on the ground from
  its outlet, a plain is a smooth cone, and the rivers on it run down its fall in ruled lines: 15.67
  ruled runs a thousand cells of course on the plains against 10.09 on 05e2daab (5.94 and 6.26
  elsewhere), the longest 96 cells due north on seed 99 (basin 603's plain, a comb of five within
  four columns), 81 on seed 1234, 70 on the site's world. The audit census gains river-course
  violations on seeds 42, 99, 59758 and 969495 (isotropy north-south on 42 and 99, aligned sides of
  73 to 97 steps, a facet of 104), and the branch is not accepted as it stands. The physics the
  smooth cone leaves out is the fill's own: a basin's sediment compacts under its own weight, more
  where it is thicker, so the plain over the deep axis of the sag settles lowest and the trunk rivers
  run along it, as the Ob and the Ganges do; the fill's compaction is `MarineSediment`'s already.
  Graded surface less the differential compaction of the column under it would put the axis back
  under the rivers without the claim's chains. A proposal, not built. 2026-10-30, TH1-3e4.
  **TH1-3e4b: graded by their rivers' catchments, the plains' rivers still rule.** Each cell is now
  graded at the slope Flint's law gives its catchment (`FlintsLaw`, `SedimentFill.Plains`), first the
  old floor's (`FloorCatchments`), then the plain's own courses', each spread across a 30 km belt
  (`GroundGaussian`). The ruled runs on the plains stand at 15.28 a thousand cells of course against
  05e2daab's 10.09 and the cone's 15.67, the longest 140 steps (seed 1234, along row 1021); at low
  latitudes, where no polar row inflates the count, 11.6 a thousand within 30 degrees of the equator
  against the cone's 11.9 and 05e2daab's 6.9. The floor's tree is not ruled (5.6 to 8.4 runs a
  thousand trunk cells); the courses over the first graded surface are (19 to 27), so the straightness
  is the march's: an eikonal surface's courses are its rays, straight wherever the grade is uniform,
  and the belt makes each trunk's grade uniform across 90 km while the interfluves all grade at one
  cell's catchment. The belt's Gaussian mean also dilutes a trunk's catchment by a cell's width over
  the belt's (the entry below). The courses' slope against catchment comes to ln S = -0.251 ln A
  against Earth's -0.35 to -0.6 (`FilledPlainRiversTest`). Proposals, not built: a belt that spreads a
  trunk's catchment undiluted; a plain graded as the steady state of a diffusive aggrading surface
  (Paola, Heller and Angevine 1992) with its diffusivity set by discharge, whose flow lines turn
  wherever the field is not uniform, rather than an eikonal distance whose rays are straight; and the
  ruled-run counter read on the ground, since along a polar row a course follows a parallel.
  2026-10-30, TH1-3e4b.
  **TH1-3e4c: graded at their trunks' grade, the plains' trunks still leave the floor's tree.** The
  belt is now the largest catchment around a cell discounted by e every 30 km (`ChannelBelt`), so the
  ground between trunks grades at the nearest trunk's grade rising away from it, and cover and surface
  are one march. The law holds (self-graded slope -0.421, the trunks at 1.000 of the law on the
  median), but on the standard four and the site's world the courses over the surface that stands run
  ruled along their trunks 3.26 times a kilometer as often as the floor's own tree (1.141 against
  0.350 runs a thousand km of trunk, runs of 136.98 km; `FilledPlainRiversTest` fails), in every band of
  latitude, and only 34 to 56% of their trunk steps lie on the floor's trunk cells (six worlds). Traced, not tuned: the surface is an eikonal,
  each cell's height the least cost of any path from the outlet, so wherever the floor's trunk bends
  further than the cone's rise off it repays, the least path cuts across the bend through cheaper
  ground and the trunk's own cells drain to that cut, a straight reach. A river grades its bed along
  its own course; a surface graded down the floor's tree itself, with the neighbor step bound kept by a
  smoothing that does not straighten, is the proposal, not built. The drawn rivers on the plains hold
  a grid bearing over 136.98 km of ground 0.645 times a thousand km of course against 05e2daab's 0.481
  (the cone's 0.769, the Gaussian belt's 0.750; elsewhere 0.348), 0.598 within 30 degrees of the
  equator against 0.421, the longest 841 km due south along a meridian at 69 S on the site's world
  (`FilledPlainCourseTest` fails). 2026-10-30, TH1-3e4c.
  **TH1-3e4d: gone.** Each channel grades its bed along its own course from its receiver as the
  receiver settled, offered along the floor's tree inside the one march (`ChannelTree`), and the
  ground beside it at the overbank's 0.25 m/km (`PlainApron`). On the standard four and the site's
  world the courses' trunks rule 1.14 times as often a km as the floor's tree (TH1-3e4c 3.26), and
  0.866 of their steps land on the floor's trunks (0.34 to 0.56), the shortfall 3,439 steps from apron
  cells, 1,127 confluences and 5,334 captures of 74,027 (`FilledPlainRiversTest`). The polar bands'
  interior runs are the router's (the entry above). 2026-10-30, TH1-3e4d.
  **R1 row steps: a run past the bar, the apron's.** `FilledPlainCourseTest`'s longest interior run
  is 416.59 km against its 394.1: 23 steps due east from (1497, 385) at 22.2 N on seed 1234 at 1,024
  rows. Relaid from the world's own erosion and plates, the plain's first grading carries a floor
  channel down column 1520 from row 381 to 385 and on south-east, and the apron west of it, reached
  by the march's side updates and not along the tree, falls due east toward it on every row from 383
  to 387: the first grading's courses there run east in parallel, 16 steps from (1504, 385), 290 km.
  The second grading lays its channels along those courses, and the drawn river rides them. The
  same apron stands on R1's base floor (16 steps from (1504, 385) in its first grading, a 20-step
  run, 362 km, from (1500, 385) in its second), where the river from the range turned south at
  (1497, 385) and no drawn course took it. R1's re-eroded floor sends that river into it. Routed on
  the sheet's steps the head's first courses break once more (15 steps, against 16): on each row's
  steps a course's run along a row is as long on the ground as at the equator, where the sheet's
  shortened it by `cos^2(latitude)`, 0.86 at 22 degrees. The ruled course is the march's straight
  characteristic beside a straight channel, the plains' grading's, and the bar is 05e2daab's,
  measured on the sheet's steps. Not fixed in R1.
  2026-10-31, R1 row steps.
- **The overbank's grade decides whether the plains keep their channels (TH1-3e4d, measured).** Run
  at 0.1, 0.25 and 0.5 m/km on seed 42 and the site's world, Earth's range: at 0.1 the courses' trunks
  rule 2.12 times a km as often as the floor's tree and 0.62 of their steps land on its trunks, both
  failing, and the interior's longest run within 60 degrees is 807 km; at 0.25, 1.18 and 0.81; at 0.5,
  1.13 and 0.85, with the relief across the plain at 29 to 30 m, the top of its band. At 0.1 a
  channel draining less than about 170,000 km2 grades steeper than its apron and is beaten by it, so
  the apron, a plane falling to the trunk, carries most of the plain. The constant stays at 0.25,
  inside Earth's 0.1 to 0.5 and set before any world was graded; but the pass holds over the upper
  half of Earth's range and not the lower, which the owner should weigh. 2026-10-30, TH1-3e4d.
- **A trunk's apron captures its neighbors sooner than Earth's yazoos are taken (TH1-3e4d).** The
  channel is the plain's low line, where on Earth an aggrading trunk stands on its own ridge a meter
  or two over its backswamp; so a tributary running beside a trunk is taken by the trunk's apron
  after `S_ob d / (S_t - S_trunk)` of ground, 35 km for 10^4 km2 within two cells of a 10^6 km2 trunk.
  Measured on the head: 5,334 of the trunks' 74,027 steps land off the floor's trunks as captures of
  another branch. The physical refinement is the alluvial ridge, superelevation at a scale finer than
  a cell, a later chunk. 2026-10-30, TH1-3e4d.
- **The filled plains hold more lakes since TH1-3e4c (measured; `FilledPlainLakeTest` fails).**
  Pooled over the standard four and the site's world at 1,024 rows, lakes cover 1.335% of the filled
  plains against Earth's land's 1.07% (TH1-3e4b 0.744%): the site's world 2.30% (1.47 to 2.52 million
  km2), seed 7 1.35%, seed 99 0.95%. The site's largest lie on its sags' own cells, laid to their graded
  surface, where TH1-3e4b's smaller lakes lay: near (661, 849) 517,000 km2 against 182,000, near
  (1390, 445) 270,000 against 42,500, near (856, 749) 250,000 against 31,000. The plains graded at their
  trunks' grade are flatter (5 m above the nearest trunk 50 to 100 km from it on the median, against
  TH1-3e4b's 13 m), so a depression on them floods further; what closes the depressions is not traced.
  With the candidates not stopping at other plains' cells the pooled share is 1.178%. 2026-10-30,
  TH1-3e4c.
  **TH1-3e4d: traced and gone.** Most of those lakes, 0.943% of the plains on TH1-3e4c's worlds and
  0.594% on 05e2daab's, were pits the rivers' routing surface dug: it lowered every land cell by the
  relief finer than a cell (`ChannelFrame.routingSea`), whole under hundreds of meters of fill, and on
  a plain graded a few centimeters a kilometer that relief's variation from cell to cell closed 24 m
  pits. The glaciation's bend explained 0.046%, its carving and dams 0.136%. The routing now buries
  the relief under the fill (`UnresolvedRelief.buriedRelief`), and the plains are graded and laid in
  their channels' frame, so a thin edge meets the hills' channels: pooled 0.203% (`FilledPlainLakeTest`
  passes; seed 7 0.043%, the site's world 0.478%). Without the frame, with the burial alone, 159 of 374
  plains with a trunk had their rim band lower than the trunk on the median, against 62 with it.
  2026-10-30, TH1-3e4d.
  **TH1-3e4d's fix round: the shore.** The laying buried the bedrock's relief capped at the
  shoreline; the routing buried the whole relief and capped it after, so a coastal plain was routed
  under relief its bedrock never held, up to 166 m below the level it was graded to (25,511 filled
  cells on the five worlds), and fill a lower sea left as land was lowered by its ground's whole
  relief (11,588 cells). The routing now buries the bedrock's relief over the shore; the two agree
  to within the cut's own move of the shoreline from the laying's (at most 1.45 m). The plains whose
  rim band stands below their trunk fell from 62 of 488 to 11 of 488 on the worlds as built, and the
  plains' ground in pits the routing digs from 0.139% to 0.021%, none where the fill covers the
  crests (`FilledPlainInversionTest`, `FilledPlainRoutingPitTest`). 2026-10-30, TH1-3e4d.
- **The buried relief's hypsometry is an assumed shape (TH1-3e4d).** A cell's area below each height
  is taken as the one-parameter power law that holds the measured integral of 0.43
  (`UnresolvedRelief.HYPSOMETRY_POWER`); the GMRT boxes the integral was measured on would give the
  shape itself, and have not been read for it. 2026-10-30, TH1-3e4d.
- **The flat-crust control drowns at its rim too (TH1-3b, measured; recorded in
  `GroundTextureTest`).** The quiet land's sediment fills the cratons' sags on the control as on
  the worlds, so its drowned crust lies within 800 km of the crust's edge as the worlds' does
  (0.966 against 0.985, the bar 0.80) and the clause, armed, can no longer tell the crust's profile
  from the sediment. A control with the sags left open, or one read inland of the reach, would
  bite again. 2026-10-27, TH1-3b.
- **Other guards read a sea without the sediment (TH1-3b, found; not changed).** Since TH1-3 the
  engine's sea is `SeaLevelStage.apply(erosion, plates, config)`, the sediment laid and the water
  stood over it, but `GlacialBasinShapeTest`, `IceSheetTest`, `IsostasyTest`'s stripped range,
  `WaterlineBasinTest` and `SnowBalanceAuditTest` still rebuild their sea from
  `SeaLevelStage.apply(world.erosion.height, config)`, the plain cut of the eroded height, which
  stands the sea lower by what the sediment displaces (100 to 240 m at TH1-3) and leaves the basins
  unfilled. TH1-3b moved the two ice helpers
  (`sheetThicknessMetres`, `reportBudget`) to the engine's sea, which took `GlaciationLatticeTest`'s
  till away; what the others read on the wrong sea is not measured. 2026-10-27, TH1-3b.
- **A filled basin's age is the median age of the crust under it (TH1-3, a stand-in).** The fill
  gives a basin its catchment's rate over the basin's age, and nothing in the history dates a sag:
  the median crust age makes a craton's sags billions of years old, where Earth's intracratonic
  basins (Michigan, Hudson Bay, Williston) began subsiding near 500 Ma on far older crust, and a
  rift's basin the rift's age. Since most sags fill either way the answer rarely changes; the
  partially filled ones (seed 22's) would. The history could date a sag by when its crust last
  cooled or was loaded. 2026-10-26, TH1-3. **TH1-3b:** with the quiet land's 12 m/Myr over such an
  age, a basin's catchment owes it kilometers of rock a cell, so nearly every closed basin fills to
  its spill: the filled plains carry 0.94 lakes a million km2 at 1,024 rows against Earth's land's
  9.1 (their area under lakes is Earth's, 1.06% against 1.07%, `FilledPlainLakeTest`). Earth's
  closed basins stay open where they keep subsiding or are young; dating the sags would decide
  which. 2026-10-27, TH1-3b.
- **The continental rise's gradient has no primary source (TH1-3).** `SeaConfig.continentalRiseGradient`
  is 1 in 125, ETOPO5's median gradient between the 3,000 and 4,000 m isobaths at 39 km cells, which
  the margins' design read as the rise. The rise guard reads Earth's figure back through the same
  instrument, so it holds the shape and not the source. A measured rise profile (Harris and others'
  2014 rise areas give its extent, not its gradient) would replace it. 2026-10-26, TH1-3.
- **The drowned basins are drained once (TH1-3).** With the sea held by volume the cut has no slack,
  so every basin the outlet passes opened would ask for the cut again, and each round ran the
  sixteen passes over the same sills (seed 8 at 512 rows: four rounds, 51 s); TH1-1c's share cut
  broke after its first round because the enclosure rule always left its share under the slider's.
  Now the passes run once and the cut is found once more on the notched ground, which moved the
  stand 2.5 to 7 m on the worlds measured; a basin the lower stand closes again stays at its own
  level. 2026-10-26, TH1-3.
- **The planet's water stands hundreds of meters under the datum (TH1-3, measured; recorded in
  `IsostasyTest`).** With Earth's water poured on Earth's share of crust the sea stands 147 to 599 m
  under the isostatic datum, where a standard continental column stands at the declared freeboard,
  on the five worlds at 256 rows (seed 7 furthest); TH1-2c's crust, drawn for the slider's share,
  landed it inside 300 m. The ocean's mean depth is Earth's within 4% (3,855 m against ETOPO5's
  3,702 at 512 rows), so the question is whether the declared freeboard, the standard column, or
  the basins' room near the coasts is what is off; Earth's freeboard argument (the water and the
  continents' volume setting the shore near the continents' mean) is the reading to make first.
  2026-10-27, TH1-3. **TH1-3b:** read; the erosion stage's even sinking of the ground (the entry near
  the top) is most of it, and it does not move the coast. 2026-10-27, TH1-3b.
- **On seed 59758 the lake fans run straight along their ground (TH1-3, measured; recorded in
  `DeltaOutlineTest`; untraced).** The curved lake fans put 3.6% of their perimeter in axis-aligned
  runs past a lobe's reach, as long as 48 cell widths, and the square control 3.7% in runs to 74; the
  sea lobes stay at 0.6%. Both fans read alike, so the straight edge is the ground the fans are laid
  on (a filled plain's or a lake's edge, or the map's own) and not the fans' outline. Rule 13 asks
  that edge be found and taken out. 2026-10-27, TH1-3.
- **The site's world keeps a large inland body, and it is islanded (TH1-3, measured; recorded in
  `ExtendedProvinceTest`).** On Earth's crust at 0.96 of Earth's water the site's world at 1,024
  rows holds a body of 1,029,829 km² the ocean cannot reach, carrying 14 islets under 10,000 km²,
  13.6 per million km² against Earth's drowned platforms' 8.4 at most; TH1-1c's site world, on the
  crust its 0.62 sea drew, held a 794,000 km² lake with 4. The margins' and basins' sediment left it
  unfilled; the standard four at the same grid hold no body past the bar. 2026-10-27, TH1-3.
- **The sill case turns on one world (TH1-3, recorded in `OutletIncisionTest`).** Counting the
  outlet's step into the water now leaves the largest drowned basin larger, pooled over the five
  sill seeds (0.2386% of land against 0.2011%), because seed 718106's grows from 0.28% to 0.51%; the
  other four move by less than 0.06%. The synthetic sill this entry's older form asked for is what
  would settle which rule cuts deeper. 2026-10-27, TH1-3.
- **The ocean floor's depth by age rises 60 m between 73 and 102 Myr (TH1-3, by design).** Crosby
  and McKenzie's old branch carries their 250 m oscillation, whose slope outruns the branch's own
  between those ages; `IsostasyTest` now holds the floor monotone along the root branch and within
  the oscillation's amplitude beyond it, and the oldest floor below the join. 2026-10-27, TH1-3.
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
- **TH1-2c grew the Earth-likeness suite's failure set (recorded under `LAW_SETS_EVERY_CUT`; the
  humid-channel regression is TH1-1c's to check).** On the final worlds seed 42's humid country
  carries 1.52 times the channel per unit of land that its semi-arid country does (Moglen, Eltahir and
  Bras have it below one; the pooled four read 1.10), seed 99's drainage density peaks in HUMID and
  not in a dryland, and the pooled coast reads a box-counting dimension of 0.798 (it was 0.787 when
  recorded; Earth's 1.25). The humid country's channel is the one to check first, together with the
  ordering finding above: whether the relief held above a channel since TH1-2b is what lifts the
  humid country's density is not yet measured. 2026-10-26, TH1-2c. **TH1-1c, checked:** with the
  rivers routed and cut on their channels (`ChannelFrame`) the humid country carries less channel
  than the semi-arid country on every standard seed (the initiated network's wet-side ratio 0.996,
  0.951, 0.933 and 0.836 on seeds 7, 42, 1234 and 99; the merge's seed 42 1.52), and
  `EarthLikenessTest`'s humid clauses no longer fire; its recorded set moves for the re-record, to
  seed 99's bifurcation ratio of 5.45 and the coastline's dimension of 0.766. The worlds changed with
  the splits too, so the ordering's own share is not separated. 2026-10-26, TH1-1c.
- **The land between 1 and 2 km stands just over the spread of Earth's continents (TH1-1c,
  recorded).** `MountainRangesTest` holds the standard worlds' land to ETOPO5's ice-free figures
  within the standard deviation of Earth's six continents' own (mean 673 +- 226 m, 1 to 2 km 0.147
  +- 0.080, above 2 km 0.058 +- 0.043). TH1-1c's worlds read 811 m, 0.230 and 0.079: the 1 to 2 km
  band 0.003 over (the TH1 merge 0.226, a hair inside). The back-arcs' heat (the entry above) and
  the cratons' relief (three times Earth's shields') both lift it. 2026-10-26, TH1-1c.
- **The new worlds moved two sea-and-ice findings (TH1-1c; review before recording).**
  `SeaLevelHistoryTest`: the lowstand leaves 1.49 times the estuary mouths pooled over seeds 7, 42
  and 1234 (1.33, 1.20, 1.94) against the bar of 1.5, a clause recorded and armed at nearly every
  change of ground since K2; recorded. `GlaciationCombTest`: the ice's comb of grid-bearing bars in
  seed 42's standing water moved from TH1-2c's 2.69% to 3.94% (bar 2.0%). H5 once found that
  converting every unreachable body ponds a drowned tract's channels into such bars; whether the
  water the ocean cannot reach, now land at its own level, is what grew the comb, or the new
  history's seed 42, is not separated. 2026-10-26, TH1-1c.
- **Two rift-identity clauses read the new seed 42 (TH1-1c, recorded).** `RiftIdentityTest`: at
  1,024 rows one of seed 42's 16 half-grabens is a stretch one cell long, which the walk reads as no
  length at all (under the 21 km bar); and the case that cuts a gap out of a rift to watch the
  other stretches keep their half-grabens finds the cut leaving one stretch more than its geometry
  expects ([6, 5] against [5, 4]), the rift having moved with the history's splits. A walk that
  gives a one-cell stretch its cell's width, and a case that picks its rift by geometry rather than
  by seed, would settle both. 2026-10-26, TH1-1c.
- **A lake fan is laid as a strand one cell thick, doubling back at its end (TH1-2c, recorded under
  the geometry guard as `LAKE_FAN_STRANDS`; the next erosion chunk).** `GeometryGuardTest`, seed 99 at
  512 rows, "lake fans" under the creases detector: 7.04 against a bar of 6.15, a 173 degree turn at
  (884, 446). A dump of the deposition mechanism round it shows seven cells of fan in row 446
  (columns 884 to 890) with none in the rows above or below, and a second strand of ten cells in row 447
  (891 to 900) stepping one row down from its east end: two runs along a row meeting at a one-row step,
  which is what the detector reads as a crease. Why the fan lies in strands is not traced. Rule 13.
  2026-10-26, TH1-2c.
- **A sheet's outer margin stops at the snow balance's zero line (TH1-3d B2, attempted; not
  settled).** The sheet is the frozen ground, land whose provisional balance is positive, so it has
  no ablation zone: the ice ends where its accumulation ends, and on the site's northern plain,
  where the climate's latitude-only terms put that line on one row, its edge runs along the rows
  (the southernmost sheet row per column 101 to 111 over a thousand columns at 1,024 rows; the
  northern sheet's longest outline run 37 cells against 63.5 allowed). Earth's margins lie where
  the arriving ice has melted (Weertman 1961; Cuffey and Paterson 2010, chapter 8). Tried: the
  stage's own continuity, the balance summed down the surface flow, each pass freezing the bare land
  the outflowing edge cells' ice reaches among their eight neighbours and drawing the ice again
  (`GlaciationStage`'s regime split, bodies, profile and flow). On the site world at 1,024 rows it
  did not settle: 5,413 cells on the first pass, then 2,143 falling to 211, and still 313 on the
  32nd, the stage taking 76.5 s against 5.5. The balance it spends is the bare ground's, and over the
  polar deserts beside the sheets that is a hair under nothing, so continuity carries the ice on
  across them a ring a pass. What it wants: the balance read on the ice's own surface, higher and
  colder than the bare ground (`SnowBalance`, with the dome's lapse), so the ablation zone is the
  surface's; and the advance solved in one sweep down the ground beyond the edge (the flux spread
  to every lower neighbour, so the ring follows the outline rather than a flow grid's bearings)
  rather than a ring a pass, with its card path. Kept from it: ground the sheet closes round is
  covered where the ice flowing in outlasts its melt (`freezeEnclosedGround`), which took the site's
  round pool. A symmetric plain under a line-like dome can still give a straight margin; the root is
  the climate's latitude-only terms. Rule 13. 2026-10-28, TH1-3d.
- **A bare cell on a sheet's edge is a round notch in it (TH1-3d, seen; not fixed).** The surface is
  the lower envelope of the profiles rising from every margin cell, so a single bare cell standing
  into the ice is a point the profile rises from in every direction: a half-disc notch in the ice,
  seen on the site's northern edge near (1,040, 95) at 1,024 rows. Enclosed, the same cell was the
  site's round pool, now covered; on the edge, only the outer margin's advance above covers it.
  Rule 13. 2026-10-28, TH1-3d.
- **The thin line of water along the site's northern ice edge (TH1-3d, seen; not traced).** Short
  lakes one cell wide lie along the ice's edge on the northern plain, in the ground the load's bend
  presses down beyond the margin. Unchanged by TH1-3d. 2026-10-28, TH1-3d.
- **Coastal lowlands level to a meter over Uyuni's area many times (TH1-3d, found; not traced).**
  `GlacialBasinShapeTest`'s slab clause, not run since TH1-3, finds land within a meter of one
  height over 290 to 717 cells at 1,024 rows (seed 7: 717 cells, 274,540 km2, from (98, 721) at 1.8
  m above the stand), against Uyuni's 27; recorded at 32 cells. Read on 8c091190 the same: none of
  seed 7's 717 cells is frozen or moved by the ice, so the ice did not make it; it is low ground
  standing at the stand, the likeliest the laid sediment's plains or the margin's fill (TH1-3 and
  after). The clause also prints its cell's column and row by the grid's height where its width is
  twice that, so (98, 1442) is (98, 721). 2026-10-28, TH1-3d.
- **Lakes on the ice by the poles (TH1-3d, measured; recorded in `SheetLakeTest`).** With the
  bowls filled and the enclosed ground covered, 147 lake cells stand on the ice of 493,064 on the
  standard four and the site's world at 1,024 rows (8c091190: 1,297, the site's 947 among them).
  Seed 42's 114 lie within four degrees of the north pole on 2,700 m of ice at one level, 2,131 m,
  and are gone with the ice load off: the bend is deepest by the pole, where `Isostasy.Flexure`
  mirrors the load across the map's edge, and the surface, which sinks by the bend, holds a hollow
  there. Continuity would fill it as it fills the bowls; the bend near a pole is the globe's work
  (beside `HISTORY_LINES_AT_THE_POLES`). Seed 99's 26 by (785, 76) keep 10 with the load off, on ice
  of 300 m with a few cells under 100 m, not traced; one of seed 7's lakes laps a sheet cell from
  the valley glaciers' ground. 2026-10-28, TH1-3d. With the plate bent on the sphere (TH1-3e) the
  standard four and the site hold 137 (on 9745016a with the frame, 165: seed 42 141, of them 135
  within four degrees of the pole, seed 99 23, seed 7 1), all seed 42's: a lake of 97 cells at 89.0
  degrees north on 2,024 m of ice, one of 34 at 83.0 on 2,081 m, and six cells of a margin lake at
  67.3 south. The bend there is the plate's, within 9.1 m of 864 (1.1%) of one solved on a flat grid
  at the pole at half the row height, and the half-turn alone left the hollow as it was (140 cells
  within four degrees). The summit of a dome is flat, the bend is deepest under its thickest ice, and
  the surface sinks by the bend, so a closed hollow ten to twenty meters deep stands on top; the ice's
  flow would fill it, which is this entry's continuity, not the plate's. 2026-10-29, TH1-3e.
- **The plate's card passes are slower than the processor's (TH1-3e, measured; kept for the rule).**
  `GpuIsostasy` gathers the caps' load and assembles the bend in 9.2 ms on the parity fixture at 512
  rows against the processor's 5.6 ms (that figure includes the comparison's loops), an RTX 3070 Ti:
  each pass is a few multiplies a cell, so the uploads and the read-back are the cost. The card is
  asked only with acceleration on, and the transforms between the passes stay on the processor. Worth
  it only if the transforms go to the card too, which would keep the buffers there; the flexure is
  0.10 s a call at 1,024 rows. 2026-10-29, TH1-3e.
- **A small planet narrows the plate's hand-overs (TH1-3e, derived; not met by any world made).**
  `PlateOnTheSphere` hands one piece over to the next across three flexural parameters on the ground,
  and a band poleward of the equator's is as wide as the six-percent bound allows, about
  `0.117 / tan(latitude)` radians: 4.2 degrees by the cap at 58. Below a radius of about 41 flexural
  parameters, 2,800 km at the default 30 km elastic thickness, a band there is no wider than its
  hand-over, and the layout hands over across half the band instead (`layBands`), so the blend's own
  slope may pass the bound there. The planet's size as an input will meet it. 2026-10-29, TH1-3e.
- **The sheet mask's edge runs along a row again (TH1-2c, recorded under the geometry guard's
  `ICE_EDGE_ALONG_A_ROW` name; TH1-1c or the next ice chunk).** `IceSheetTest`, "the sheet mask's
  edge follows the ground": the largest sheet's longest straight run lies along bearing 0, 38 cells on
  seed 718106 against 36.2 allowed and 45 on seed 7 against 42.4. It is the crease the geometry census
  records on the sheet's ground (seed 7: 44 cells at (917, 9) near the north pole), read by the mask's
  own instrument; the two were not matched cell for cell. Rule 13. 2026-10-26, TH1-2c.
- **Near 80 degrees an eastward fall draws as lines along the rows (R1 row steps, seen in renders;
  left as it is, beside the sheet mask's edge).** On each row's steps a cell's diagonal near a pole
  lies almost due north or south (80 degrees off east at 80 degrees of latitude), so a descent within a
  few degrees of east takes the step east nearly every time and a river falling gently east draws as a
  line along a row; on a planar margin, as a block of parallel lines. Seed 59758 at 1,024 rows, its
  plain at 79.6 S, where the sheet's router drew an arc (`pair-s59758-arc-courses` in R1's renders):
  the drawn courses hold one bearing along a row for seven steps or more 155 times poleward of 75
  degrees and 167 times from 60 to 75 (R1's base, 89562028 as 9442cefe: 67 and 85; down a meridian
  1 and 8 against 10 and 47). In a window of 81 columns by 41 rows about the plain (columns 261 to
  341, rows 944 to 984), 53 such runs of 7 to 16 steps, most in two blocks, one running east from
  columns 261 to 272 (rows 958 to 982) and one running west from columns 327 to 341 (rows 947 to
  984), 17.8 to 60.6 km each on the ground (the base: 8 runs there, 17.4 to 44.8 km). Every one is
  under the 137 km a ruled run needs on the ground (`RuledLines.RULED_RUN_KM`), so none is counted
  as ruled there; they show on the drawn courses and not on the drawn map. The longest run along a
  row on the ground is 116.2 km poleward of 75 degrees (the base 116.7) and 156.6 km from 60 to 75
  (the base 135.5). The draw reads the bearing among eight neighbors only; a draw that reads
  it finer, or a grid whose cells stay near square on the ground, is the owner's question.
  2026-10-31, R1 row steps.
- **The history's continents run straighter than Earth's at a tenth of the map (TH1-1, recorded;
  TH1-1b, measured again).** D3's straight-run instrument (windows a tenth of the map wide whose
  halves turn under 10 degrees, `CrustMeasures.straightShare`) reads the crust's edge at 0.30 pooled
  over the standard worlds at 512 rows (0.31 the ensemble's median), against TH1-1's 0.35, main's 0.34
  and Earth's 0.15 (ETOPO5's 2,000 m isobath at 512 rows, the same instrument); corners 0.37 to 0.40
  (Earth 0.29) and divider dimension 1.14 to 1.16 (Earth 1.17). TH1-1b assembles the supercontinent
  from continent-sized blocks docked one at a time (`TectonicHistory.supercontinentCells`), which took
  the site world's 718106 from one cap whose east and west coasts were meridians to a lobed assembly
  whose east coast is a gentle arc. What is left straight is split about evenly between the rifted
  margins (0.27 to 0.37 of their windows) and the blocks' outer arcs (0.22 to 0.36). Tried and not
  kept: craton-sized blocks (35 on Earth), which read 0.19 to 0.22 but string every continent into
  round beads and scatter the land into many small continents; a wander at the supercontinent's own
  scale over the blocks (0.31); and rifts drawn along the sutures' own line rather than the belt's
  width (0.32). What would settle it is a rift that follows its belt's curve and steps by transforms
  at every scale, as Earth's margins do (TH1-2's rifts, TH1-3's margins). 2026-10-21, TH1-1b.
  **TH1-2, measured again and not fixed.** The same instrument over seeds 7, 42, 1234, 99 and 718106
  reads 0.341 on the standard four against TH1-1b's 0.307, each seed straighter or level: the upper
  plates' shortening takes a margin's crust back from its trench evenly along the trench, so an
  active margin's edge follows the boundary's line. Tried and not kept: the ocean floor's ridge and
  transform anisotropy on the continent's steps of a split's path too (`TectonicHistory.stepAnisotropy`),
  which read 0.297 pooled over the five but split 14 plates where the history split 24 (seed 99 two
  against eight), since a cut's transform steps open nothing and the split is taken only where the
  cut opens; carrying it means weighing a cut's opening along its ridge steps alone, a change to the
  cycle TH1-1b holds. 2026-10-24, TH1-2.
  **TH1-2b, moved and not settled.** What makes the narrow ribbon continents: a later cut drawn
  along a young rifted margin, whose stretched crust the cut's cost read as weak as an old suture's
  (half ordinary ground, a craton four times it), so the cut ran a margin's width inland of the
  first and sliced a strip off (seed 7's two strips in the north-west). Now a stretched margin is
  weak only while hot, its strength back at the plate's thermal time constant; a cut takes the
  ridge-and-transform steps through continents as through floor; and its opening is weighed on its
  ridge steps alone, the transform steps (within Bird's 20 degrees of the motion) opening nothing.
  With the advancing plates' coupling read from Heuret and Lallemand's table (the entry below), the
  standard worlds read 0.310 (seeds 7, 42, 1234, 99: 0.271, 0.297, 0.302, 0.371; TH1-2 0.341, Earth
  0.146), fifteen seeds 0.30 to 0.32 across the runs, the site world 0.25 against 0.36; corners and
  dimension as before, splits 3.3 a world against 3.8. Ribbons are fewer but some remain (seed 42's
  south). Measured: the upper plates' shortening alone carries 0.015 of the share over fifteen seeds
  (0.050 on the standard four), since a margin trimmed evenly along its trench follows the
  boundary's line. 2026-10-25, TH1-2b.
  **TH1-2c, moved and not settled.** Two findings. The spiral lattice drawn round the planet's own
  axis carried its neighbors' bearings into the edge along the map's rows: over forty seeds the edge
  read 0.318 of straight runs on lattices whose axis was the planet's (as drawn, and turned about
  the polar axis) and 0.300 on three tilted ones (2.4 to 2.8 standard errors apart); each world's
  lattice now lies at a turn its seed draws (`TectonicHistory.latticeTurnOf`), and fifteen seeds read
  0.287 where they read 0.324, the standard four 0.285 (Earth 0.146). And what still makes the
  ribbons: a split's cheapest path runs through the weakest ground, and every deformed belt is half
  ordinary ground where a craton is four times it, so a continent parts along its belts, and the belts
  behind an active margin run parallel to the trench (of the ten continental splits in the
  histories of seeds 7, 1066, 42, 1234, 99 and 718106, three ran 400 to 1,000 km behind their
  plate's trenches along its Andean belts and sliced off strips of 400 to 1,900 lattice points, four
  followed old sutures and three both; seed 7's long strip in TH1-2b's world was cut at 65 Ma along
  a suture parallel to its margin and cut again at 50 and 10 Ma). Tried and not kept: the belts weak only
  while their back-arc or orogen is hot (Hyndman et al. 2005's strength against temperature,
  hardening at the back-arc's 251 Myr), which moved the cuts off the old sutures onto the live arcs
  and sliced more strips (seed 99's at 25 Ma along 333 points of Andean belt 370 to 710 km behind
  its trench), 0.308 against 0.324 over fifteen seeds with seeds moving both ways. What would settle
  it is a split that opens only where the plate is pulled apart across it, a back-arc only where its
  upper plate retreats (Heuret and Lallemand 2005). 2026-10-25, TH1-2c.
  **TH1-1c, built and not settled.** A split now opens where the plate's forces pull it apart along
  a line drawn through ground equally strong everywhere, its course guided by weak ground only
  within a rifted margin's width of that line; a continent opens only where the cut opens across
  it, and a cut in a back-arc only behind a plate retreating from its trench
  (`TectonicHistory.splitForForces`). The standard four read 0.303 of straight runs (the merge
  0.285, Earth 0.146): the worlds are new, and the straight share did not fall. 2026-10-26, TH1-1c.
- **The ranges stood a third of their crust's height after the rounds; held at TH1-2b, with what
  is left (TH1-2, recorded; TH1-2b, found and fixed in part).** TH1-2 read 79.5 km of range above
  1,500 m per million km² of land against Earth's 197. Two causes. Earth's figure counted the ice
  domes of Greenland and Antarctica, 12,093 of its 29,391 km of axis; read without them Earth's rock
  ranges run 116.2 (`MountainRangesTest`). And the rounds graded each cell as a reach of channel, so
  a belt sank to the share of its steady fluvial relief the grid resolves, by Flint's and Hack's
  laws a third at 512 rows and a half at 1,024 (measured on seed 42: the belts kept 0.34 and 0.50 of
  their plate-stage height above a fixed datum, 1.45 times apart against the laws' 1.44): the relief
  of the reaches finer than a cell, which the history's crust stands on, was worn away again. The
  cell's ground now stands over its channel by that relief, at the steepness the history's own wear
  needs (`UnresolvedRelief`). The standard worlds read 93.0 (bar 58.1, passing); the young belts
  keep 0.74 to 0.88 of their mean height (seeds 7 and 42). What is left: the linear law makes the unresolved relief
  linear in the erosion rate, where Earth's 39 km boxes of active ranges hold 1,250 to 1,890 m of
  relief over rates a hundredfold apart, as Lague (2014) finds the steady state needs `n` near 2;
  read from the thickening rate instead of the wear the relief ran to 6 km at the thickest
  collisions, so the wear's is the one used. 2026-10-25, TH1-2b. **TH1-2c:** the steepness now follows
  Lague's compilation, `n` near 2 (`UnresolvedRelief`): on the standard worlds' high young belts the
  cell's mean over its channel reads 125 to 655 m on collision belts and 49 to 330 m on Andean ones at
  512 rows (tenth to ninetieth percentile; the linear law 40 to 1,109 and 6 to 281), against
  Earth's 39 km boxes of ranges whose ground stands above a kilometer, 343 to 1,098 m at the median
  range by range (GMRT). The square-root law narrows the spread toward Earth's; both stand short of
  Earth on the Andean belts, the reach above a channel head (the hillslopes) being outside it.
- **Young ranges stand behind fewer advancing margins than Earth's (TH1-2b, recorded).** Of the
  present trench points where a continent's plate advances on its trench, 0.333 on the standard
  worlds have a young range within 750 km (`MountainRangesTest`; seeds 7, 42, 1234, 99: 0.48,
  0.31, 0.29, 0.25), against Earth's 35 of Heuret and Lallemand's 38 such segments on ETOPO5 (0.92,
  bar 0.83). At the plate stage the same reading is about 0.77; the rounds lower the arcs and
  thrust belts there below the threshold, those belts' excess, and so their unresolved relief, being
  small. Earth's ranges behind its slow margins (Cascadia, Mexico) are the Cordillera's, inherited
  and hot; the history's arcs and thrust belts are short-lived where its trenches move, and the
  back-arc's heat stands only under its extended crust (the entry below). 2026-10-25, TH1-2b.
  **TH1-2c, raised and still short.** With the hot back-arc behind every live trench the standard
  worlds read 0.652 (seeds 7, 42, 1234, 99: 0.58, 0.68, 0.73, 0.59; bar 0.834). Each lever alone, on
  TH1-2b's lattice: the heat 0.333 to 0.735, the square-root law 0.329, both 0.716. At the plate
  stage 0.96 of the points carry a range (pooled); of the 1,828 the finished map loses 432 to the
  erosion stage (their highest smoothed ground within reach 2,226 m at the plate stage and 1,236 m
  after, at the median; the passing ones lose 918 m too: the arcs and thrust belts behind the trench
  are cut by the replay and the rounds, the belts at large keeping 0.755 of their height on seed 42),
  121 stood low already and 84 have little land in reach. The hot back-arcs alone stand 1.4 to 1.6
  km, at the threshold. What it needs: the erosion stage's cut on the narrow belts behind a trench
  held against the history's own wear there, as TH1-2b held the belts at large. 2026-10-25, TH1-2c.
- **The history's back-arcs are hot over about twice Earth's share of the continents (TH1-2c,
  measured).** Hyndman, Currie and Mazzotti (2005) find every back-arc hot across its whole width
  and the mobile belts covering nearly a quarter of the continents; the history now marks a
  back-arc's width behind every live trench, cratons left out, and the plate stage stands it on the
  heat Hyndman (2015) measures, 1,600 m over a craton, cooling at 251 Myr from its trench's death.
  The standard worlds' continental crust is 0.37 to 0.56 hot, heat-weighted: the history's
  continents meet about twice Earth's trench (the crust-area entry), and its trenches die and move
  often. The land reads a mean of 834 m and 0.085 above 2 km on the
  standard worlds (Earth's ice-free land 673 m and 0.058 on ETOPO5 at 512 rows), 0.226 between 1
  and 2 km (`HypsometryTest`: Earth 0.154 +- 0.033), and range above 1,500 m runs 228.5 km per
  million km2 of land, twice Earth's 116.2 (`MountainRangesTest`). Not tuned, and not re-read
  against the datum: the datum is Earth's platform, a quarter of it hot, and taking that quarter's
  heat off every column moved the land's mean by 5 m, the percentile cut following it; what moves
  the land is how much of the crust the history leaves hot.
  2026-10-25, TH1-2c. **TH1-1c, measured and recorded; not the trench's length on the mean.** The
  history now records its trenches step by step (`TrenchRecord`). The trench under continental
  upper plates averages 23,600 to 38,600 km over the histories of the standard four (pooled about
  29,900; the site's world 17,500, assembled seeds 8 and 22 24,600 and 24,100), against Earth's
  20,000 to 23,500 in Heuret and Lallemand's oceanic subduction zones and 34,800 at most with every
  zone Bird counts that they left out (`TectonicHistoryTest`): not twice Earth's. The heat-weighted
  share is 0.38 to 0.49 on the standard four and 0.18 to 0.23 on the site's and the assembled worlds
  (Earth's mobile belts nearly a quarter), and most of it is the last 25 Myr's marks (0.24 to 0.35
  of the continents on the standard four, where Earth's live continental back-arcs, 22,000 km of
  trench by a 620 km band, cover about 0.07). The trenches keep their places (0.85 to 0.93 of a
  step's continental trench points stood at a trench the step before); what grows is the present
  trench on dispersing worlds (seed 99's from 17,700 km 80 Myr ago to 59,000 now), with 12 to 20%
  of the marks laid behind intra-oceanic arcs on a continent's plate. Why the dispersing worlds'
  continents meet more trench toward the present is not found; `TectonicHistoryTest` records the
  share against a bar of three eighths. 2026-10-26, TH1-1c.
- **The Andean ranges stand on the hot back-arc's plateau, less dissected than Earth's (TH1-2c,
  recorded).** With the heat the Andean stratum is held for the first time, 18 ranges over 39,410 km
  on the standard worlds, mean crest 2,816 m: crest zone low 0.083 and width CV 0.172 against the
  least dissected of Earth's (Mexico's 0.133 and 0.185; the Andes 0.312 and 0.455), high run 727 km
  and 2.08 massifs per 1,000 km inside Earth's (`MountainRangesTest`). The heat is a smooth field 75 km
  wide, and the ranges stand on it as on a plateau the rounds have not cut into valleys; Earth's
  Andes are cut by its wet north's and glaciated south's rivers. 2026-10-25, TH1-2c.
- **The site world's oldest extended crust lies under the ocean its columns stand above (TH1-2c,
  recorded).** On the world the lattice's turn now draws for seed 718106 at the site's settings, the
  extended province is 0.886 land against the 0.947 its columns predict on the stage's own heat
  and the plate stage's own waterline (`ExtendedProvinceTest`, bar 0.897). The 827 drowned cells
  are all in the ocean, not in an enclosed sea, at a margin; they were stretched about 185 Myr ago
  behind a trench that died about 177 Myr ago (half the heat left), most with 30 to 40 km of crust.
  The plate stage already stands them there (0.887 above the finished shoreline), so it is the
  platform's ground and not the rounds; what lowers it under its columns is not found.
  2026-10-25, TH1-2c.
- **The unresolved relief and the back-arc's heat have no card path (TH1-2b).** Both are per-cell
  passes on the processor: the relief is read once and spent inside the rounds' incision, which has
  no card path, and the heat is a Gaussian blur in the plate stage. 2026-10-25, TH1-2b. **TH1-2c:** the
  back-arc's age is read onto the map by the crust map's pass, card included (`GpuCrustMap`); the
  heat's blur and the relief stay on the processor. **TH1-1c:** the rivers' channels, the ground
  less that relief (`ChannelFrame`), are a subtraction on the processor ahead of routings that have
  no card path, the rounds' and the river stage's.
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
- **Glacial carving does not run in the belts' replay (TH1-2).** The ice carves the present ranges
  after erosion, as it always has (`GlaciationStage`); the replay of the belts' window runs rivers
  and slopes only, so the cirques and troughs of the window's glaciations are not in it. What it
  needs: the window's climate, where the replay takes the opening climate's rain, and a sheet and
  valley-glacier pass inside the replay's rounds. 2026-10-24, TH1-2.
- **Hovius's outlet spacing is not yet an instrument (TH1-2).** The brief asks the transverse
  valleys' spacing against Hovius's ratio of a range's half-width to its outlets' spacing, 1.91 to
  2.23 over eleven orogens (Hovius 1996, as Talling et al. 1997 give it), treated statistically. At
  1,024 rows a range's half-width of about 170 km spaces its outlets some 80 km apart, four cells; an
  instrument needs the range front on each flank and the outlets of the basins that reach the main
  divide crossing it. The chained lakes inside ranges the design saw are counted in the TH1-2 report,
  not guarded. 2026-10-24, TH1-2.
- **The belts' replay has no card path but its crust's (TH1-2; BR1).** It costs 2 to 3 s a world at
  512 rows and about 12 s at 1,024 (`BeltErosion`); its rivers' flood and order are sequential, and
  its slopes' sweeps are the rounds' and would go to the card's sweep (`ErosionAccelerator.erode`)
  with a mask of the belts, which the card's sweep does not take yet. 2026-10-24, TH1-2. Since BR1 the
  replay's crust bends the plate every round, and the flexure's gather and assembly go to the card
  through `IsostasyAccelerator` when the world asks for it, as the rounds' do; the transforms stay on
  the processor, and the loss and the rebound's update are two passes over the map on the processor
  a round; the crust adds 10 to 11 s a world at 1,024 rows. Since BR1's fix round the replay's sweeps
  move a volume between rows (`BeltSlopes`), so the card's sweep would take each row's two exchange
  shares with the belts' mask, held to the processor's answer as the rounds' sweep is.
- **The replay's sweeps come a whole number a round (BR1's fix round, measured).** `BeltErosion`
  sweeps the slopes `ErosionStage.sweepsFor` over `ErosionConfig.hydraulicRounds` times a round,
  floored and at least one, as `ErosionStage` sweeps between the rounds, so where that is not a whole
  number the slopes are swept less or more a year than the debris travel asks. At the grids built
  today it is whole at the shipped step (2, 4 and 8 a round at 256, 512 and 1,024 rows), but
  `BeltReplayTest`'s convergence clause at 256 rows asks half a sweep a round at its quarter step
  and gets one, 427 sweeps against the half's 213: the clause's finest halving doubles the slopes'
  law. Scheduled by the year instead (the sweeps due by the end of each round, its whole share of
  the count over the rounds), the step and the half are the same to the bit and the quarter changes
  the polar band's share by 0.0013 and the whole map's by 0.0008. A planet size that makes the count
  fractional would want the schedule by the year, in both. 2026-10-31, BR1.
- **The replay at its own step cuts less than at a finer one (TH1-2, measured; BR1).** On seed
  42 at 256 rows its rivers cut 370, 431 and 465 million km3 at its step, its half and its quarter
  (`BeltReplayTest`): first-order convergence, the change halving from 76 m to 42 m a cell, so the
  converged cut is about 500 million and the shipped step's a quarter under it. A higher-order step,
  or a finer one on the young belts only, would close it. 2026-10-24, TH1-2. Since BR1, counted on
  the ground and with the crust answering every round, 433, 465 and 483 million km3 (d60c01d8's
  sheet counted 670, 816 and 928): the change falls from 32 to 18 million, so the converged cut is
  about 506 million and the shipped step's 14% under it.
- **The Mountain height dial is retired (TH1-2).** It set the stamped Andean belts' height
  (`tectonics.andeanHeight`), and those belts no longer exist: the belts are the history's crust.
  An old link's `mountains=` is set aside with the usual notice. A physical replacement, if one is
  wanted, would be an input the physics takes (the plates' coupling, the orogens' wear time), not
  an outcome. 2026-10-24, TH1-2.
- **The design's Earth figures for the ranges came from a cut-down grid (TH1-2, measured; TH1-2b,
  settled).** The whole of ETOPO5 read 0.092, 3,010 km and 1.12 because the instrument read the
  ice domes of Greenland and Antarctica as ranges (crest zone low 0, a high run their whole length).
  The bars are now Earth's own ranges read by the same instrument on the same grid, ice left out,
  each stratum held to the least dissected of its kind (`MountainRangesTest.EARTH_RANGES`). The
  old stratum is held to every high ground on Earth's old crust at 500 m, swells and traps included,
  since a world's old stratum takes the same; held to the two old orogens alone it failed (high run
  699 km against 626, massifs 1.79 against 3.28). 2026-10-25, TH1-2b.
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
- **What TH1-2 moved in the everyday tier (recorded).** On the history's new worlds, each a known
  failure against its finding: the land holds too little above 2 km, 2.9% against Earth's 11.3%
  (`HypsometryTest`, where TH1-1 recorded the opposite miss), and the isolated wet spots the high
  ground raises fall to 0.18 of Earth's (`RainPlacementEarthTest`), both the scarce high ranges of
  the entry above; the sea-level cut on seed 7 lands 1,204 m under the declared shoreline at 256 rows
  (`UnitsTest`), that seed's crust having lost an eighth of its area (the area entry above); seed
  1234's July boundary layer follows the drag balance at r = 0.305 against a bar of 0.50
  (`BoundaryLayerTest`); the site world 718106 carries a sheet again, 1,642 m thick over 509 km,
  under Greenland's divide (`IceSheetTest`); seed 42's cold coasts settle 1.5% better than its warm
  (`OceanCurrentTest`); one realm's piece is stranded in another at 256 rows (`RealmSpreadTest`);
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
  its own surface, seed 1's dry basin, and both of the Caspian clauses. Four classes ran out of
  heap together and passed alone (`GlaciationLatticeTest`, `IceSheetTest`, `LakeWaterBalanceTest`,
  `RealmIdRangeTest`), as at TH1-1b. In `:cartography`'s deep tier the relief's exaggeration
  sweep finds no clear exaggeration at all on the gallery ground, its first step already pinning a
  face of the cone (NaN, which the clause as written let pass and so read as fixed), the ground the
  replay dissects being steeper in its tail; `EarthSizeGeometryReport` ran out of heap with the rest
  and passed alone. In `:desktop`'s, seed 42's widest river stroke at 1,024 rows stands at 4.864 px
  against the full pen's 4.915, and four sea cells come back above the stated sea level, as at C1b.
  2026-10-25, TH1-2.
- **`:ui`'s tier fails as it did on TH1-1b (measured at TH1-2).** Eleven of its 160 tests fail on
  both trees alike: `BugReportTest` expects the ocean coverage at 62% where the default has been 71%
  since TH1-1, and nine cases that generate worlds run out of the test task's heap in
  `OceanStage.cancellableRound` (`CartoucheTest`, `GenerationProgressTest`, `SavesAndExportsTest`,
  `SettingsTest`, `WorldLinkWorldTest`). Not TH1-2's; a heap for the task or smaller worlds would
  settle the second. 2026-10-24, TH1-2.
- **The ensemble's intermediate worlds (TH1-1 and TH1-1b, measured).** Over the predeclared seeds 1 to
  30 at 512 rows, 9 assembled (largest landmass at least 0.75 of the land), 15 intermediate and 6
  highly dispersed (under 0.39); over the validation seeds 1001 to 1030, 10, 10 and 10
  (`ContinentalConfigurationEnsembleTest`); TH1-1 read 11, 11 and 8, and 9, 12 and 9. The calibration
  hypothesis is 25%, 60% and 15%: no category absent or grossly over-represented, the calibration set
  near it, the validation set's intermediate low (10 of 30, a count that low under 1% likely under the
  hypothesis) and its dispersed high (10, a count that high 1.0% likely). The phase draw now follows
  Earth's tenures, a supercontinent standing 0.31 of a 600 Myr cycle (`TectonicsConfig.assembledShareOfCycle`), so a
  world still assembled is drawn a little more often than TH1-1's 0.23. The largest landmass's median
  0.50 and 0.56 (Earth 0.54), Korcak's K 0.40 and 0.42 (Earth 0.51). Some assembled supercontinents
  close round an interior sea (seeds 1, 9, 23): their blocks dock wherever they reach the assembly's
  edge inside one hemisphere, and the ring they make encloses ocean floor. 2026-10-21, TH1-1b.
  CP1 followed each world through its history and pooled the sixty: 21 intermediate on 89562028
  against the once-in-a-thousand bar of 23, the miss two-sided, assembled 24 and dispersed 15 against
  the hypothesis's 15 and 9; 18 once the build's retried partition rebuilt three worlds dispersed
  (16, 1001 and 1004, the last the frozen world), recorded (`ContinentalConfigurationEnsembleTest`,
  assembled 24, dispersed 18). On CA1's worlds 20 intermediate, 31 assembled and 9 dispersed, the
  calibration set's 16 assembled over its once-in-a-thousand bar; on CP2's, whose stage reads the
  crust's layout more nearly (4 of the 53 worlds away from a phase's edge disagree, against 6), 18,
  32 and 10, both sets' 16 assembled over it, recorded (CP2). The breakup is not
  fast: three or four releases inside 20 Myr, the last pair holding 30 to 86 Myr, later continental
  cuts 28 to 182 Myr on, a rift span of 152 Myr over long-broken worlds (docs/DESIGN_LEDGER.md,
  CP1). 2026-10-31.
- **The interior platforms drown under the shape noise (CP1, measured).** The plate stage drowns
  continental crust far inside its edge that the crust's own Airy columns hold above the cut, and
  parts the ensemble's landmasses there: of the drowned crust, 0.09 to 0.61 lies more than 300 km
  inside the edge on stop 1's seven worst seeds, and 0.46 on the median of the sixty (0.50 with the
  crust read by elevation; 50 and 51 of the 60 above Earth), against Earth's 0.291 (ETOPO5 at 512
  rows, the land at 29% of the area, the crust above 2,000 m below the cut;
  `CrustMeasures.interiorDrownedShare`).
  Decomposed cell by cell, the shape noise is the most negative part of the stage's height on 94.6
  to 99.6% of those cells, -305 to -805 m on their mean; the texture, the stamped-belt subtraction
  and the pelagic rise are nothing there, and the blurred heat and the basin fill lift them. The
  cells stand 9 to 32 m over the Airy cut, which falls at the standard column's freeboard (374 m)
  because Earth's 29% of land runs out inside continents covering 41% of the sphere; any
  negative noise drowns them. The fix belongs to the plate stage: the interior's long-wavelength
  relief held to the shields' measured spread, or the platform's freeboard against Earth's interiors,
  which stand higher than their rims. Printed by the ensemble, no bar. 2026-10-31. CP2 built the
  first and armed the clause (at most 42 of the 60 over Earth's, a sign test): 52 and 53 on CA1's
  worlds, 48 and 54 after; the rims are what stand too high (above, CP2).
- **The history has no rift phase (CP1, measured).** A release's first gap is ocean floor in the
  release's own step: `fillGaps` lays it before `classifyBoundaries` has stretched a margin, so the
  stretch pool is empty, and new floor lies between two continents in the draw's own step on every
  broken world (0.3 to 4.8 Myr after the drawn date). Earth's rift phase at the model's own opening
  rates, the margin's extension `riftedMarginWidthKm × (1 - 1/BETA_AT_BREAK)` (225 km) over the
  first rift's opening, is 2.3 to 17.4 Myr, 7.6 on the mean; the land stands assembled 33 to 49 Myr
  after the draw on the history's lattice, so a rift phase would explain a fifth of that lag, the rest
  being the releases' sequence and pieces rejoining. Built, it needs stretched crust laid before
  floor and a rifting state apart from the breakup's date, `present()` exporting the first floor's
  date or NaN and never a future one (the ensemble's hemisphere bins and `TectonicHistoryTest`'s
  speed sample read it). 2026-10-31.
- **A still margin does not start subducting under its own weight (CP1, not built).** Li and Gurnis
  (*A simple force balance model of subduction initiation*, GJI 232, 2023) find the hinge's bending
  resistance and the isostatic force that would drive spontaneous bending both near 2 × 10^12 N/m,
  friction and basal shear adding to the resistance, age not deciding it, and no spontaneous
  initiation in their non-linear models; initiation is induced. So slab pull is not booked on old
  floor at a still margin; the frozen world's cause was the build's partition, now retried
  (`TectonicHistory.MAX_FAILED_SPLIT_DRAWS`). 2026-10-31.
- **The land's hemisphere over the cycle (TH1-1, measured; TH1-1b, the crowding closed).** The
  share of all land in each world's most land-rich hemisphere (`CrustMeasures.landHemisphereShare`,
  4,000 centers) reads a median of 0.82 over the sixty ensemble seeds at 512 rows (10th to 90th
  percentile 0.67 to 0.93; 25 of the 60 at or under Earth's 0.811), against TH1-1's 0.974 (one world
  of 60 at or under Earth's). By the time since the breakup began: 0.91 where it has not begun (20
  worlds), 0.88, 0.78, 0.72 and 0.69 over 0 to 50, 50 to 100, 100 to 150 and 150 to 200 Myr (TH1-1:
  0.98, 0.966, 0.911, 0.886), against Earth's 0.81 some 200 Myr after Pangea began to part: the
  continents now part at Earth's speeds (the plates' slab resistance, TH1-1b), and a world as far
  into its dispersal as Earth now holds its land a little less in one hemisphere than Earth does,
  where TH1-1's held it far more. `ContinentalConfigurationEnsembleTest` holds the median of the
  worlds broken 150 Myr ago or more under 0.849, midway between Earth's and TH1-1's. 2026-10-21,
  TH1-1b.
- **The narrow seaways inside the continents, by age (TH1-1, measured).** Water within 400 km of
  land on both sides along a row, a column or a diagonal, equatorward of 70 degrees, in pieces at
  least 800 km across: 7 to 30 a world over the sixty ensemble seeds (median 18.5) against Earth's
  26 read the same way on ETOPO5 at 512 rows (its marginal and inland seas, from the Mediterranean,
  Black, Caspian, Red and Baltic seas to Hudson Bay, the Gulfs of California and Saint Lawrence and
  the Indonesian seas). Of the history's 1,094, 415 lie on ocean floor or rifts under 50 Myr old
  (a median of 6 a world, 1 to 19), 318 on older, and 361 on drowned continental crust with no rift.
  The young ones follow the cycle: 10.1 a world where the breakup began under 50 Myr ago, 8.5 at 50
  to 100 Myr, 6.1 at 100 to 200, and 3.0 where it has not begun. 2026-10-20, TH1-1.
- **The rifts are common on some worlds (TH1-1, measured; TH1-2, redrawn).** Seed 7 carried 456
  whole half-grabens at 1,024 rows (`RiftIdentityTest`), the others 36 to 509. Most of them were not
  rifts: a divergent boundary with continent on one side and ocean floor on the other, the ridge a
  continent had already parted from held against its edge for a step or two by the lattice's slow
  opening, was drawn as a rift valley along the coast. TH1-2 draws a rift only with continent on
  both sides (Bird 2003 counts a boundary deeper than 2,000 m oceanic), and the ridge's own relief
  only on the floor's side. At 512 rows the standard seeds, 718106 and 59758 now carry 0.6 to 7.9
  thousand km of rift in all, the longest 289 to 1,412 km and 8 to 78 half-grabens, where TH1-1b
  carried 2.4 to 29.8 thousand km, the longest 468 to 16,144 km and 26 to 264 half-grabens; Earth's
  continental rift boundary is 27,472 km in all (Bird 2003, Table 3), its transitional steps
  included. A rift still runs along its split's path, straight where the path is (the straight-edge
  entry above). 2026-10-24, TH1-2.
- **The history's lines near a pole run along the map's rows (TH1-1, recorded).** The crust's
  edge, the plate boundaries and the coast and contours drawn on them run 36 to 307 steps along a
  row within a few degrees of a pole on the standard worlds, and the plate boundaries' bearing
  count reads 1.5 to 1.8 east-west over the whole map: on the ground they project 0.98 to 1.08 as
  far east-west as north-south, on the map 1.57 to 1.68, the equirectangular grid's own stretch
  (`GeometryFindings.HISTORY_LINES_AT_THE_POLES`). The census reads the map, and the history is
  drawn on the sphere. Whether the census should read a line's run on the ground near the poles, or
  the map should draw them otherwise, is a question for the drawing. 2026-10-20, TH1-1.
- **The history's worlds move the climate's guards (TH1-1, recorded).** With continents inside
  plates and the sea at 71% of the planet the land carries desert at x0.36 Earth's share
  (`WaterColumnEarthTest`; it was x0.85 at W2h on main's worlds at 62% sea) and imports 50,397 km3
  of water a year at Earth's land area, 97 past the top of Rodell's range (`RainPlacementEarthTest`);
  one boundary-layer reading falls outside and the drag balance's correlation drops to 0.35
  (`BoundaryLayerTest`); seed 7's coldest eastern-boundary water lies at 48 degrees
  (`ColdWaterPlacementTest`), its sheet stands 4,803 m, 27 m past Earth's deepest sounding
  (`IceSheetTest`), and seed 99's planet stands at 13.04 C (`SeaSurfaceEarthTest`); on the 12,000
  km calibration planet two seeds' flanks are combed down the columns past the factor
  (`CombGuardTest`). Each runs as a known failure under TH1-1; which part is the sea level and which
  the history is not separated. Clauses recorded on main pass on the new worlds and are armed, some
  of them (the lakes' pieces and basins, the peoples' unsettled land, the land's rain against its
  potential) after failing on the history's first worlds: they sit at their margins and come and go
  with the ground. 2026-10-21, TH1-1.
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
- **The history's crust stands less of the world above the datum than the slider asks (TH1-1,
  recorded; TH1-1b, two of three causes fixed).** Three causes were read apart on the coverage seeds
  at 256 rows. The slider was a share of the map's cells and the history's crust a share of the
  sphere's area, so the same crust drew 0.35 of the cells near the equator and 0.47 toward a pole:
  fixed, the sea's share is now by area (`SeaLevelStage.shorelineForFraction`, `SeaShareTest`).
  Stretched margins stood as if cooled for good from the moment they rifted: fixed, they carry
  McKenzie's heat (`Isostasy.Columns.stretchedThermalBuoyancyMetres`), worth a median 140 to 310 m on
  the standard worlds, whose margins are mostly old. What is left is the history's crust drowning
  more of itself than Earth's: before erosion, 0.36 of it on the mean of the calibration seeds 2001
  to 2030 (0.25 still assembled, 0.46 most rifted) against Earth's 0.29 to 0.30, its rifted margins
  up to a fifth of its crust on a much-rifted world (Earth's slope and rise, below the shelf break,
  0.16 of its crust on ETOPO5) standing below the shelves Earth's sediment builds, while the platform
  still drowns its own share of the crust never stretched (0.15 to 0.22 of all the crust; Earth's
  shelves 0.15). On the plate stage's height the cut lands 77 to 404 m under the datum on four of the
  five seeds and 30 m over it on 718106; on the finished world, after erosion has lowered the land,
  `IsostasyTest` reads 144 to 644 m under it (seed 7 the furthest; TH1-1: 196 to 901), a known
  failure. Drawing the crust for the history's own 0.36 lands the uneroded cut on the datum (the
  calibration mean 12 m under) but on 0.45 of the planet, and the extra crust, drowned, parts the
  land: the ensemble went to 7, 24 and 29 assembled, intermediate and dispersed, the land
  hemisphere's median to 0.76. Not done; the margins' sediment and a stretching that grows with the
  opening (TH1-3) are what bring the drowned share back to Earth's, and the cut's place after erosion
  is the erosion's own question. 2026-10-21, TH1-1b.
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
- **What TH1-1b moved in the deep tier (recorded).** Lost their controls: the circulation's control
  ocean is solved by its cycles alone in 14 and no longer stalls, so the rescue is not exercised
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
- **The sea-level cut and McKenzie's heat on the processor (TH1-1b).** The sea's share is now cut by
  area, a weighted histogram and a sort of one bin (`SeaLevelStage`), and the plate stage's column
  carries a stretched margin's heat per cell (`Isostasy.Columns.stretchedThermalBuoyancyMetres`); both
  are per-cell passes on the processor beside the plate stage's other raster work, and belong with it
  on the card when TH1-4 moves the plate stage there. 2026-10-21, TH1-1b.
- **An assembled supercontinent left standing sheds its ocean floor into many plates (TH1-1b,
  measured).** A plate of the supercontinent that grows past Earth's largest plate, as the ocean round
  a world still assembled is consumed under it, now splits through its ocean floor only; on seed
  718106 at the defaults, never broken, the history ends with 26 plates, the largest 0.246 of the
  sphere. Earth's Panthalassa carried a dozen or so. 2026-10-21, TH1-1b.
- **On the history's dispersed worlds the land's water cycle stands off Earth's (TH1-1b, recorded).**
  With the continents parting at Earth's speeds the standard worlds' land is smaller pieces spread
  over both hemispheres, and the land's rain reads 981 mm a year, x1.30 Earth's
  (`RainAgainstEarthTest`); the rain that last evaporated from land x0.69 Earth's, the rain falling
  where the potential is under half of it x1.54, the humid continental and polar groups giving back
  x0.79 and x0.78 of Earth's share and the polar evaporating x1.51 its millimeters
  (`GroundReturnEarthTest`); the land's desert x0.44 Earth's share (it was x0.36 at TH1-1). Each runs
  as a known failure under TH1-1b; which part is the new layout and which the sea's share taken by
  area is not separated. 2026-10-21, TH1-1b.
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
- **What TH1-4 must put on the card (TH1-1).** The map pass is on the card behind
  `CrustMapAccelerator` (`GpuCrustMap`, held to the processor by `CrustMapParity`: the share 2.4e-3
  at worst against a bar of 1.1e-2, the categories differing on 1e-5 of the cells). Still on the
  processor: the history itself, about 2.5 s of the plate stage's 3.9 at 1,024 rows warm, of which
  the per-point passes are the carrying of every sample by its plate's rotation, the ownership
  raster, the gap fill's floods, the boundary classification and its arcs and collisions, and the
  lower crust's flow (ten explicit substeps over every lattice edge); and the plate stage's raster
  floods (`boundaryDistance`, `cratonInteriorShare`), main's jump flood on the processor. 2026-10-20,
  TH1-1.
- ~~**The history's continents' speeds and the cratonic plates' 28 mm a year (TH1-1, measured).**~~
  Closed by TH1-1b, 2026-10-21: the plates' balance carries the slab's resistance at the trench
  (`TectonicsConfig.slabResistanceKm`), and the plates more than half continental move at a median of
  29 to 31 mm a year after their breakup against Zahirovic et al.'s 28 (basal drag alone: 13 to 16),
  the continents parting at 33 mm a year against the 20 to 33 of today's Atlantic and Indian ridges
  (`TectonicHistoryTest`). Still off: every plate's median 58 to 62 against their 42, the plates a
  quarter to half continental 47 against 38, and a slab-pulled plate's speed still falls with its
  area (a slope of -0.23 in the logs against basal drag's -0.29 and Earth's 0.00); the ensemble's
  land hemisphere at 150 to 200 Myr reads 0.68 to 0.76 against Earth's 0.81.
- **Sea-floor age is young on some worlds (TH1-1, measured).** The floor's mean age on the map
  reads 30 to 60 Myr on the standard seeds at 512 rows against Earth's about 60 (the history's own
  ridges spread at a mean half rate of 23 to 52 km a Myr); its area falls with age as Earth's does.
  Seed 99's floor, 34.5 Myr on average and 0.048 of it older than 100, stands 5 to 6 km deep over
  0.077 of it, under `ContinentsInsidePlatesTest`'s 0.11 (recorded); seed 42's, 30.3 Myr, over
  0.120. 2026-10-20, TH1-1.
- **Fewer levels make the stationary waves' surface pressure stronger, not weaker (W2h, measured).**
  A1-3's "17 to 21% off at eight levels" was the relative root mean square of the difference from
  twenty-four levels, not a shortfall: on the benchmarks the eight-level surface pressure's root mean
  square stands 1.03 to 1.19 times twenty-four levels' and the four-level's 1.11 to 1.59, so
  `LevelExtrapolation` weakens the waves' pressure (to 0.90 to 0.99 of twenty-four levels'). On the
  standard worlds the eight-level surface pressure already stands within 7 to 9% of sixteen levels'
  (amplitude 0.96 to 0.985) and the extrapolation does not bring it nearer (0.069 to 0.090 against
  0.070 to 0.087); it does bring the 850 hPa wind under the climate's latent heating nearer (0.113 and
  0.135 against 0.180 and 0.166) and the 500 hPa omega (0.043 to 0.044 against 0.050 to 0.054). The
  order the surface pressure converges at from four to sixteen levels is 1.27 to 1.72 on the
  benchmarks but 0.0 to 0.6 on the worlds' forcing, and the winds' orders spread below zero: four
  levels are not where the error falls as a power of the spacing. Sixteen levels on the same ground
  give 14.2% desert pooled over seeds 42, 969495 and 7 at 1,024 rows, the extrapolation 13.5 and
  eight levels 12.2, at 44 to 50 s of climate against 28 to 31 and 22 to 27: the extrapolation goes
  about two thirds of the way. The correction is to be deleted when sixteen levels are affordable
  (`LevelExtrapolation`; docs/DESIGN_LEDGER.md, W2h). 2026-10-18, W2h.
- **The subtropical highs stand equatorward of Earth's in winter (W2h, recorded).**
  `MeanCirculationEarthTest`'s new clause holds the highest sea-level pressure over the sea at 15 to
  45 degrees in each half and hemisphere, over the planet's area mean, to the NCEP/NCAR reanalysis's
  1991 to 2020 half-years: the strength pools at 11.9 hPa on seeds 42, 969495 and 7 at 1,024 rows
  against Earth's 11.0 to 12.7, inside (the circulation's pressure alone, the control, fails), but the
  latitude pools at 28.8 degrees against Earth's 32.5 to 35.0: the winter hemisphere's highest sea
  pressure stands at 21.9 to 25.9 degrees on every seed, with the winter ridge (the entry "The
  seasonal circulation against Earth"). The cells' winter edge, Held's onset on the winter's steep
  gradient, is where it sits. 2026-10-18, W2h.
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
- **The ocean's stress reads the zonal cells' edges (W2h).** `OceanStage.annualStress` lays the
  zonal circulation's stress on every column (`ClimateStage.beltWindOfRows`) and the boundary layer's
  wind beyond it, which since W2h stands on cells whose edges and belts move by sector, so the eddy
  part `|V| V - |B| B` carries the belts' own shift only where the local belts differ from the
  zonal. The gyres moved by under 5% of their Sverdrup transport (docs/DESIGN_LEDGER.md, W2h).
  2026-10-18, W2h.
- **The drawing's figures on W2h's ground (recorded).** Scroll's steppe stands 23% of the way from
  its desert to its forest on the gallery's world, under the 25% bar (`ClimateTintTest`), and seed
  7's drawn coast has 940 of its 1,891 vertices where the ground and the mask agree, a hair under
  half (`CoastLineTest`); both moved with the climate, as at A1-6b, W2b and W2d. 2026-10-18, W2h.
- **Every term of the climate that knows only latitude (W2h, inventory).** Three times now a rain or
  desert edge has run along a row (F1's Hadley branch, W2b and W2f's fronts and deserts' edges, W2h's
  57.5 S and 19 S), each from a field with one value round its row. The terms that are the same at
  every longitude of a row, file and line at fac3296a, ranked by how likely each is to draw the next
  straight edge (sharp: a step, a switch, a narrow front, a clamp; smooth: a gradient only):
  1. **Which half is a place's summer** (`ClimateStage.localSummerIsJulyHalf`, ClimateStage.kt:769,
     applied 672-680): both halves' temperatures are the annual field plus a departure that is the
     row's land and marine columns by the cell's marine fraction (1488-1505), so far inland the
     switch falls on one row; at it the summer and winter rain swap, and Koppen's aridity bonus
     (2042-2049) and the monsoon-forest and savanna gates (1976-1983) switch with them. Sharp; the
     biome only. Not fixed.
  2. **The cells' edges, the polar fronts and the zero lines of the zonal wind**
     (`HadleyCirculation.Belt` 263-282, `beltWindMps`, `windMps` 305-313): the wind turns through zero
     at the cells' edge, the rising branch and the polar front, the march's sweep turns with it
     (MoistureMarch.kt:1745) and the boundary layer's air on either side has another origin, so the
     rain steps across the turn; the meridional legs `v = 0.15 u` kink at the edge and the front, so
     the convergence steps there too. Sharp; the rain. Since W2h by sector, but flat across a broad
     continent or ocean of uniform land share, and the whole hemisphere falls back to the zonal edge
     where either column never turns unstable (LocalCirculation.kt:520). The two W2h edges are this
     term: fixed in part (the cells' edges by sector); the jet's and the front's own placement by the
     sector's baroclinicity is the next step (the entries above on 57.5 S and 19 S).
  3. **The sea ice's mask** (`ClimateStage`, the `<= SEA_FREEZING_C` test at 1131, perennial ice
     850-856) on the row's sea temperature plus the weather noise and the current: a switch on an
     isotherm the noise bends at 2,400 km. Sharp; rain downwind and the biome.
  4. **The ocean's zonal stress** (`OceanStage.annualStress` 609-649, rows from
     `ClimateStage.beltWindOfRows`): the zonal circulation's edges and fronts on the same rows round
     the planet, where the atmosphere's are by sector since W2h; the curl and the Ekman pumping kink
     at them, softened by the ocean's heat diffusion. Sharp-ish; the sea's anomaly.
  5. **The biome's temperature gates** (`ClimateStage.classify` 1948-2002, aridity 2049) on fields
     that are the row's band values plus noise, lapse and the marine air: isotherms wobbled by the
     noise's 3.5 C. Sharp, near-straight only where the gradient is steep.
  6. **The band's land share** (`EnergyBalance.landFractionByBand` 926-944, `bandC` 76-80) under
     Held's onset (`HadleyCirculation.baroclinicOnsetDegrees`, gradient over a degree): a coast along a
     parallel steps the share and can pin the zonal edge to its latitude, the base every sector's edge
     is shifted from. Sharp, indirectly.
  7. **The rain blur's radius per row** (`SphereBlur`, 64-67): a whole number of cells, stepping
     between rows and none on coarse grids' tropical rows. A texture step, not a mean one.
  8. **The stratus belt** (`MoistureBudget.stratusBelt`, 100-105, 131-135): a Gaussian in latitude
     from the zonal rising branch, with a kink at the thermal equator; measured at 0.2% of a coast's
     rain. Smooth with a kink.
  9. **The sun at the top of the air per row** (`ClimateStage` 917-921, `SurfaceEvaporation`
     89-117): smooth, with the polar night's clamp. Smooth.
  10. **The upwelled water's outcrop latitude** (`OceanStage.outcropLatitude` 910-917), clamped at
      Earth's 45 degrees, not the world's own belts. Kinks; the sea's anomaly where it upwells.
  Smooth and kept: latitude and Coriolis per row, the energy balance's bands read between their
  centers (`ZonalClimate`), the storm track's eddy diffusivity (`EnergyBalance.eddyDiffusivityAt`, a
  Gaussian about Earth's 50 degrees, not the world's own jet), the drag per coarse row, the basic
  state's jets. Inert with the pressure term on: `BoundaryLayer.zonalPressurePa` and the circulation's
  pressure (the drawn sea-level pressure only), `SurfaceBelts.zonalShare` (the weather's gusts'
  constant). Listed by a read-only sweep of the climate's files and spot-checked against the code
  (the summer switch, the sweep's sign, the ocean's rows, the hemisphere's fallback). 2026-10-18, W2h.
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
- **Rivers' green corridors and wadi floors are mostly narrower than a cell (S1 Satellite look,
  round 2).** At 1,024 rows a cell is 19.6 km, and by the Nile's anchor (a 12 km valley floor for
  84 cubic km a year, widening as the square root of discharge, which the Tarim's 2 km poplar belt
  for about 5 cubic km a year agrees with) only rivers past about 220 cubic km a year water a
  cell's width; a wadi floor of 1.5 km at ten thousand square km reaches a cell only past about
  1.7 million. `SatelliteGround.corridors` draws a narrower corridor two cells wide, fainter by the
  square root of its width (an appearance choice), so most dry-country rivers show as faint
  threads and most wadis not at all. A finer drawn raster than the grid would let them be drawn at
  their own width. 2026-10-13, S1 Satellite look. **At LT1e-1** the square root went: a narrower
  corridor is spread over the two cells at its own area, so the rivers are fainter still and the
  wadi floors' raw share at 5,000-20,000 km2 is 0.047-0.055 (0.20-0.22 before), against Earth's
  massif valley floors at 1.02-1.07 of their flanks at 20 km (Hoggar, Tibesti, Air). What is left
  of a desert river's darkness on rivers over 30 km3 a year is the riverbank's anchor,
  `RIVERBANK_COVER` 0.8, the irrigated Nile's. If the owner finds the wadis gone, the knob is
  `WADI_REFERENCE_FLOOR_KM`, an appearance choice read off the composites. 2026-10-31, LT1e-1.
- **On an all-craton world the iron red covers about a third of the desert (S1 Satellite look,
  round 2).** `SatelliteStyleTest` measures strong red (over half its most) on 0.365 of seed
  969495's desert at 512 rows when every crust age is 1, against 0.373 that is at least a third
  sand; on the world's own crust it is about a sixth of the dry land at 1,024 rows. Half the dry
  land of seeds 969495 and 7 is crust of age 1, so the redness by age alone cannot pick the
  Sahara's few red ergs from its pale ones; the sand's own age (when it was last mobile) would.
  2026-10-13, S1 Satellite look.
- **The moisture march's wind slant sits at its clamp over a quarter of the dry land (S1 Satellite
  look).** `ClimateResult.windMeridional` is held to one row a column (`maxSlantRowsPerCell`), and
  at 1,024 rows the dry land's |slant| reaches that clamp from its seventh or eighth decile on seeds
  969495, 7 and 42: wherever the meridional wind outruns the zonal one, the march carries its
  moisture along the grid's diagonal. The satellite style reads the unclamped annual wind
  (`windEastwardMps`, `windSouthwardMps`) and is clear of it; whether the march's diagonal shows in
  the rain was not measured. 2026-10-13, S1 Satellite look.
- **Volcanic ground is not told apart in the satellite style (S1 Satellite look).** The world keeps
  no volcanic field; the nearest boundary's class (`nearestBoundaryClass`) is a nearest-boundary
  partition whose class lines would cut across a belt, so dark volcanic ground is drawn only where
  an active belt stands high or the ground is steep. A field of the arcs' and hotspots' own
  volcanoes would let it be drawn. 2026-10-13, S1 Satellite look.
- **A row-straight edge between dry and green ground on seed 7 (S1 Satellite look).** On seed 7 at
  1,024 rows a desert meets green ground along a nearly east-west line about 290 rows into the
  window at (192, 256); Atlas draws the same edge, so it is the climate's drought or cover and not
  the drawing. Not traced. 2026-10-13, S1 Satellite look.
- **The satellite streaks' grain is modest at 512 rows (S1 Satellite look).** On seed 969495 at 512
  the streak field changes along the wind 0.47 as fast as across it, and along the wind 0.35 to
  0.76 as fast as along each grid bearing; the row-aligned control reads 1.08 along the rows. The
  census's own isotropy test asks for 456 blocks of chords and a world's deserts give fewer than a
  hundred, so `SatelliteStyleTest` measures the grain directly; a census over several worlds' deserts
  would measure it with the census's own statistics. 2026-10-13, S1 Satellite look.

- **A drowned valley keeps its mouth's width all the way to its head (RM1).** `DrownedValleys`
  sizes each drowned cell by Leopold and Maddock's width at the catchment that reaches it, and the
  catchment barely grows down a valley, so a valley the mouth's width keeps is kept to its head at
  that width: on seed 1 at 2,048 rows, 328 drawn rivers reached the sea at the heads of channels
  one and two cells wide, half of them more than twenty cells (200 km) from the open water by the
  channel, and one dendritic network of them runs some 300 km up from its bay (the longest, 330
  cells, is the drowned basin's strait entered further down this list). A real estuary is a funnel whose width falls
  inland over a convergence length of tens of kilometers (Savenije, *Salinity and Tides in Alluvial
  Estuaries*, 2005), so most of these reaches are narrower than half a cell and would be ground
  again. RM1 carried the rivers down the channels rather than changing the ground; the funnel is a
  change to the sea stage that moves every world, and wants the estuaries' length and width
  measured on the standard worlds against Savenije's convergence lengths first. 2026-10-13, RM1.
- **`EarthSizeGeometryReport` runs out of its 2 GB heap in the drawing's deep tier.** Twice on
  RM1's branch, in `:cartography:deepTest -Pstages=rivers` run beside `:worldgen:deepTest` and
  `:desktop:deepTest`, generating an Earth-sized world (`OutOfMemoryError` in
  `BoundaryLayer.convergenceOmegaPaPerSecond` under the erosion's provisional weather); alone, on
  the same tree, it passes in nine minutes. Not traced to RM1, whose change is in the rivers stage
  after the climate; the module's per-merge heap (`cartographyTestHeap`, 2 GB) may simply be short
  of a coupled climate at Earth's size. 2026-10-13, RM1.
- **The drowned notches on a steep coast run along the rows (RM1, rule 13).** Seed 1's eastern
  coast at 2,048 rows, around sheet (1,340-1,410, 900-1,050), carries a comb of one-cell sea
  channels running due east, parallel, ten to thirty cells long: the valleys the erosion cut down a
  smooth east-facing slope, drowned. Since RM1 a drawn river runs down each, so the comb is drawn
  in river ink where it was drawn as threads of sea; the geometry census's river layer is where it
  will show. The cause is the valleys' own bearing on that slope (the coastal comb entries below),
  not the tracer. 2026-10-13, RM1.
- **The tropical interiors starve into desert under one rain law (W2b).** Since W2b the large-scale
  rain is the column law's alone, the ground's climb condenses only over Zhao and Carr's critical
  humidity, and the descent no longer takes the law's rain back; each crossing is one budget and the
  saturated column is the rising parcel's (docs/DESIGN_LEDGER.md, W2b). The land then rains 575-711 mm
  on seeds 42, 969495 and 7 at 512 rows (Earth 756-796; GPCP version 2.3's land 822) and desert
  covers 23-44% of the land (Peel's 19.1%), 42-51% of the land within 15 degrees (Earth's 5.2%): W1's
  finding, the interiors short of the water they import. `WaterColumnEarthTest` records the misses
  (desert x1.90 pooled, the tropics' band x8.73 and the polar band x4.26; land within 40 degrees x0.76
  of GPCP's; the atmosphere's water x0.70) and `RainAgainstEarthTest` the land's return share x0.78.
  W1's three remaining defects, each switched alone on W2b's branch (the switches are the maintainer's
  notes): the stationary waves' eddy winds in the column's wind, off, raise land rain by 53, 78 and
  143 mm and cut desert by 4.9, 5.3 and 9.6 points (the tropics' band by 7, 10 and 18); the ground's
  Budyko return, raised by 1/0.6 (W1 read it 40% under its regional value), raises land rain by 432,
  289 and 309 mm and cuts desert by 11.2, 7.3 and 8.4 points (the tropics' band by 22, 16 and 15); the
  calm cells, marched at their own speed instead of the least, move land rain by 3 to 18 mm and desert
  by under a point, since the crossing's own budget already holds them at their balance. The summer
  land rain's peak stays on the heat low: in each half's own rain at 512 rows, July north at 16-18,
  20-22 and 22-24 degrees on seeds 42, 969495 and 7 against main's 18-20, 20-22 and 24-26 (Earth's
  5-12). Next, by those numbers: the eddy winds and the
  return, after the tropical sea's temperature below. 2026-10-16, W2b. **At W2e** the interiors are no longer
  desert: the lifted boundary layer condenses past its own condensation level and the column law
  reads the free troposphere, so desert covers 13.5% of the standard worlds' land and the tropics'
  band twice Earth's (the entry "The deserts overshoot to the wet side"). 2026-10-17, W2e.
- **The land gives back less of its rain than Earth's because its rain falls where it cannot be
  returned, not because the return is short (W2d, measured; the cause is the rain's placement).**
  Budyko's curve, which the ground returns by, gives back 0.603 of Earth's land rain on Earth's own
  fields (CRU TS 4.07's rain and FAO-56 reference evapotranspiration for 2001 to 2010, cell by cell
  without Antarctica) against Rodell and others' 0.606; on the generated land it gives back each
  dryness class's Earth share (0.25, 0.56, 0.79, 0.95 and 1.00 under a dryness of 0.5, 1, 2, 5 and
  over, against Earth's 0.34, 0.56, 0.78, 0.94, 1.00), and the humid Koppen groups evaporate more
  millimeters than Mueller and others' (2013) Earth (`GroundReturnEarthTest`). What differs is where
  the rain falls: 43 to 51% of the land's rain falls where the potential is under half of it, on 8
  to 11% of the land, against Earth's 25.5% on 9%; and 44 to 64% of the land stands at a dryness
  over 5 against Earth's 21%. By Koppen's groups, on seeds 42 and 969495 at 512 rows, the land is
  3 to 5% tropical against Earth's 21.5% and 38 to 43% arid against 31%; on the standard seeds its
  temperate land rains 1,870 to 2,250 mm against Earth's 1,020 and its arid land 95 to 140 against
  256. The land is split into too-wet windward
  coasts and ranges and too-dry interiors, which is the rain law's and the wind's (the entries above
  on the eddy winds and the summer peak), not the ground's: the candidates within the ground's reach,
  each switched alone, move the land's rain by +21 to +39 mm (a forest's deep-rooted Zhang curve
  everywhere, the potential raised a fifth) where W1's blunt raise of the return by 1/0.6 moved it by
  +289 to +425. Recorded in `GroundReturnEarthTest` (the share under half the potential x1.83, the
  groups' shares and millimeters). Next: the column's rain law over land and the eddy winds, which
  decide where the rain falls. 2026-10-17, W2d. **At W2e** a third of the land's rain falls
  under half the potential (x1.30 of CRU's), from nearly half; the land returns 0.60 of its rain
  (`RainAgainstEarthTest`, armed). 2026-10-17, W2e.
- **More of what the land evaporates rains on land again than Earth's (W2d, recorded).** van der Ent
  and others' (2010) continents rain 57% of their evaporation back on land; the standard worlds rain
  0.70 of it on 6eb31400 and 0.73 once the root zone's store moved the dry half's return into the wet
  half, whose air rains on the land it crosses (`GroundReturnEarthTest`, x1.28, recorded). The
  precipitation recycling ratio stands inside Earth's band, 0.37 against 0.40. Not traced: the
  continents' size and shape against Earth's, and the summer peak's placement on the heat low, both
  keep the land's water over land. 2026-10-17, W2d.
- **The lakes and wetlands give nothing back to the air (W2d, noted, not measured).** The march's
  ground return is each cell's own Budyko share of its own rain; the runoff that reaches a lake, a
  floodplain or an endorheic basin and evaporates there (`LakeWaterBalance`'s open-water loss) never
  enters the march, so the water of an inland sea leaves the climate's budget. On Earth the curve on
  each half-degree cell's own rain already gives Rodell's land share, so the term is a few percent of
  the land's return there; on these worlds, whose rain is twice as concentrated on the windward
  ranges and whose lakes stand over the Caspian's share, it may be more. Measure the lakes' and
  playas' open-water loss against the land's return before deciding whether the climate should read
  the rivers. 2026-10-17, W2d.
- **The deserts overshoot to the wet side once the climb condenses past the boundary layer's own
  condensation level (W2e, recorded; the subtropical highs' correction is the counterweight).** With
  the column split into a boundary layer and the free troposphere (docs/DESIGN_LEDGER.md, W2e) the
  standard worlds at 512 rows carry 13.5% desert pooled against Peel's 19.1% (`WaterColumnEarthTest`,
  x0.71, recorded), the horse latitudes' band 0.63 of Earth's and the tropics' twice Earth's 5.2%
  (band 0 x2.16, recorded); on seeds 42, 969495 and 7 at 512 rows 6.8, 11.6 and 16.4%, within 15
  degrees 10.8, 7.7 and 7.4%. The land within 40 degrees now rains x0.84 of GPCP's and the land
  imports 39,500 to 47,000 km³ a year at Earth's land area, both inside Earth's; what is short is the
  dry subtropics' desert, which the high-pressure systems' strength sets. Still x1.74 of Earth's land
  stands over five times drier than its potential (`RainPlacementEarthTest`, recorded) and x1.30 of
  Earth's share of the land's rain falls where the potential is under half of it
  (`GroundReturnEarthTest`, recorded): the windward coasts' and the eddy winds' share. Not tuned: the
  queued correction to the highs is the counterweight. 2026-10-17, W2e.
- **The stationary waves' eddy winds still dry the land, now through the free troposphere (W2e,
  measured).** The eddy winds act at the levels above the boundary layer (690 to 810 hPa where D2
  measured them) and so, since W2e, on the free troposphere's water alone. Switched off alone on
  seeds 42, 969495 and 7 at 512 rows they raise the land's rain by 68, 62 and 143 mm and cut desert
  by 5.5, 9.0 and 9.8 points (to 1.3, 2.6 and 6.6%); D2 measured 6 to 10 points with them in the
  column's wind. Their divergence of the free troposphere's water out of the continents is what
  is left of the interiors' drought. 2026-10-17, W2e.
- **High tropical ground still rains near the lowland on some worlds (W2e, measured).** Over the
  land within 30 degrees the ground over 1,500 m rains 0.76 of what the ground under 200 m rains,
  pooled on the standard worlds at 512 rows (CRU TS 4.07 over the CPC's half-degree elevation, 0.56;
  D2 read 3.5 to 7 times on 6d5257e2), seed 99 0.22 and seed 7 1.10. On seeds 42 and 7 the land
  over 2,500 m rains 1,500 and 1,330 mm, most of it the lifted boundary layer's condensate on
  windward ranges (1,200 and 690 mm), against Earth's 569; seed 969495's plateau rains 640. Two
  things to measure: where the boundary layer is saturated at the ground the cap condenses what the
  cell's colder air cannot hold and the lift condenses the climb too, so a saturated layer climbing
  a slope rains early (the total over a climb is the water it brings, but its place moves up the
  slope); and the plateaus' boundary layers are fed by their own ground's return. 2026-10-17, W2e.
- **Fewer isolated wet spots than Earth's (W2e, recorded).** D2's measure (land raining over 500 mm
  and over twice the land 160 to 320 km round it) covers 0.0019 of the standard worlds' land at 512
  rows against 0.0067 of CRU's (`RainPlacementEarthTest`, x0.28, recorded); on 6d5257e2 x1.92, the
  round wet blobs over isolated high ground. Earth's are its isolated mountains and volcanoes; the
  march's lifted air rains only past its own condensation level and the column law no longer reads
  the ground's saturated column, so a lone peak with dry air round it rains little. Whether Earth's
  spots are windward slopes of lone peaks, which the climb read at 15 km could not hold at 512
  rows, was not measured. 2026-10-17, W2e.
- **The tropical land's column holds half the Amazon's water (W2e, measured, not fixed).** Over the
  standard seeds' lowland land within 10 degrees under 500 m at 512 rows (seeds 42, 969495 and 7) the
  column holds 30 to 34 mm in either half (the boundary layer 12 to 14, the free troposphere 18 to
  20) of 62 to 67 mm saturated, 0.47 to 0.54, against Manaus's 55 to 60 mm of 73 in the wet season
  (Schiro and others 2016), the boundary layer's surface air at 0.47 to 0.55 of saturation. The
  regions' budget per half-year, seed 42's July half: rain 1,462 mm (the column law 1,389, the lifted
  condensate 72), the ground's return 852, P - E 609 mm or 6,900 km³ a half-year; the boundary layer
  brings in 52,800 km³ across the region's edge on its own wind and carries out 48,500, the free
  troposphere 63,100 and 60,500, and the boundary layer sends 14,100 km³ a half-year up into the free
  troposphere, 9,700 of it its converging air. The free troposphere's humidity there reads 0.56 to
  0.58 on the law, so its rain stops at 1,000 to 1,400 mm and the column keeps what the law leaves.
  The land's boundary layer is dry because its only source is the Budyko return of its own rain:
  next, the return's rate inside the wet half (a soil store drawn at the potential, W2d's candidate)
  and the convective exchange over land, whose air a dry free troposphere's base dries.
  2026-10-17, W2e.
- **The convergence closure rains what the boundary layer sends up at once (W2e, measured; off by
  default).** `ClimateConfig.convergenceRain` now rains the free troposphere's arriving water at its
  own faces' convergence. Switched on, on seeds 42, 969495 and 7 at 512 rows, it rains 128 to 203 mm
  a year of the land's water at once, the land rains 46 to 59 mm more and desert falls 3.3 to 7.2
  points, and over the tropical lowland the free troposphere holds 1 to 2 mm less (17.7 against 19.7
  on seed 42) and its law humidity reads 0.55 against 0.58. Off, the default, converging air builds
  the free troposphere's water and the law rains it, which is Bretherton's relation; no defect in
  the default world. Kept as the control. 2026-10-17, W2e.
- **The free troposphere holds one relative humidity from the boundary layer's top up (W2e).** The
  boundary layer's top exchanges air with the free troposphere at its radiative subsidence, 3.5 mm a
  second (`MoistureMarch.exchangeVelocityMps`), because the free troposphere's lowest air is read at
  its own mean relative humidity and the saturation of the layer's top: the trades' cloud layer,
  13.0 g/kg over EUREC4A against the subcloud layer's 15.1 (Galewsky and Los 2026), is in that one
  humidity with the dry air above the inversion. With the cumulus' own mass flux, 15.2 mm a second,
  the trades' boundary layer stood at 0.59 of saturation and the sea evaporated half again its water
  (measured at W2e); with none, 0.9. A free troposphere with its own vertical profile, or the cloud
  layer as a third layer, would let the observed mass flux stand. The trades' surface air now stands
  at 0.68 of saturation and 14.2 g/kg over a 26.5 to 28 C sea against EUREC4A's 0.716 and 15.1
  (`RainPlacementEarthTest`, inside). 2026-10-17, W2e.
- **A world drying toward nothing ends in the westward sweep's debt (W2e, measured).** The westward
  sweep's faces draw on the eastward rows beside them, and what the eastward row cannot pay waits in
  its bank (A1-6b). In `MoistureClosureTest`'s world with no source, run past three laps since W2e's
  march settles on the whole planet's rain, the march's storage falls below zero, to -1.6 of a start
  of 38.6 after ten laps, while every lap still closes its budget: the debts of rows that dried
  before they could repay. In a world with sources the next lap's parcel pays them. The clause now
  reads its closure against the water each lap moved. 2026-10-17, W2e.
- **The march settles in more laps than W2d's, by less (W2e, W2f).** The two layers exchanged their
  water a lap behind each other at W2e and the march settled in 15 to 17 laps on seeds 42, 969495
  and 7 at 512 rows against W2d's 10 to 12. At W2f the free troposphere takes in the boundary
  layer's water of the same lap and the loop settles in 11 to 13 (`MoistureMarch`, "The exchange
  inside the lap"); a world's four climate runs at 1,024 rows take 46 laps, from 64, against W2d's
  38. What is left of the gap was not traced to one cause: the atmosphere's heating loop, whose
  residual wanders between 0.005 and 0.008 over the last laps under a bar of 0.006 (the per-lap
  residuals of the lap probe at 512 rows), is the criterion that settles last on seeds 42 and
  969495, and the year's rain change on seed 7. The boundary layer still takes in the free
  troposphere's water of the lap before everywhere but in the cells the boundary layer crosses
  westward and the free troposphere eastward, the only ones where it comes second. 2026-10-17, W2e;
  2026-10-18, W2f.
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
- **Lakes of a few cells come and go with any change of the rain (W2f, recorded).** The pieces
  guard (`LakeBodyTest`, armed at W2e) finds two lakes of 6 and 3 cells in two pieces each on seed
  42 once the rain moves by a few tenths of a percent, and the dry basin on seed 1 keeps a lake that
  is not marked endorheic (`LakeWaterBalanceTest`, armed at W2e). Both were recorded at F1, armed
  at W2e and are recorded again. What decides them is a few cells at the margin of a hollow's
  saddle (H1 found a three-cell lake whose surface stood at the ground of the one cell between its
  two hollows, to the sixth place), which no chunk's rain can be asked to leave alone; a margin in
  the lake stage would let the guards stay armed. 2026-10-18, W2f.
- **The ice sheets' thickest moves by up to 44% on a few tenths of a percent of the rain (W2f,
  recorded).** `IceSheetTest`'s thickest sheet, a recorded failure against Earth's, reads 5,094 to
  7,352 m on seed 7, 4,782 to 5,323 on seed 42, 6,380 to 6,415 on seed 718106 and 6,362 to 6,501
  on seed 59758 between W2e's ground and this one's. Not traced; the record holds the failure, not
  the number. 2026-10-18, W2f.
- **The atmosphere is a quarter of a lap now (W2f, measured).** A coupled lap at 1,024 rows costs
  118 ms to solve the atmosphere, 124 to build the next seasons from it and 10 for the heating,
  252 ms beside the march's 657, of which about 115 are its reseason and the ground's return. Over
  46 laps that is 11.6 s of a climate run's 49.5. The per-cell parts, 186 ms of the 252
  (`BoundaryLayerCostTest`), are the graphics path's next candidates after the march's own, and the
  back-substitution's `ComplexBlockTridiagonal.solveBlock` is 34% of the atmosphere's samples.
  2026-10-18, W2f. With the march on the card (W2g) the atmosphere is the larger part of a lap. The
  back-substitution belongs on the card only in double precision, its pivots being refused below
  1e-13 of a block's largest entry (`SINGULAR_SHARE`), which a single cannot hold; and in double
  precision it is small work, each wave's system 150 blocks of 31 complex unknowns on Earth's grid,
  under a gigaflop a lap over both halves' hundred waves, a few milliseconds at this card's double
  rate (an estimate, not measured), bound by the 150 blocks' dependence rather than by the rate. It
  pays only with its factors kept on the card for the run (about 700 MB) and the per-cell carrying
  of the forcing and the response there too, so a lap's fields do not cross each way. 2026-10-18, W2g.
- **The march's reseason recomputes what a lap does not change (W2f, measured, not fixed).** A lap's
  reseason builds each season's ground pressure, layer depth, saturated column, cap, sea humidity
  and suppression from the air temperature, the sea and the ground, which the atmosphere's lap does
  not move (only the winds do: the transport, the climb, the descent and the sea's transfer). The
  saving was not measured; the largest of the recomputed terms was the descent's lift yield, which
  W2f tabulated (`ColumnWater.saturatedLiftYield`). 2026-10-18, W2f. The card's path does not
  (`MoistureMarch`'s `reseasonForDevice`): it builds the air's fields again only where the next
  season's air, sea, ice or inversion differ, and keeps the descent's yields for the run; the
  processor's path is unchanged. 2026-10-18, W2g.
- **`IceSheet.VIALOV_SHAPE` is read through a lazy delegate in the climate's hot loop (W2f,
  measured, not fixed).** The execution sampler puts 2% of the climate's samples (12% of those
  outside the march and the atmosphere) at the getter (`IceSheet.kt`, the table's `by lazy`
  field), read at every cell of the ice pass; a plain field would not pay the delegate's check.
  2026-10-18, W2f.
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
- **The pressure term and the interiors' rain (W2e, recorded).** The subtropical continents' summer
  coasts draw the wind on at +0.09 m/s pooled, a hundredth under the bar, seed 1234's equatorial
  continent blowing off its coasts in both halves (`PressureWindTest`, recorded; F1 read the same);
  and the interiors' rain spreads as widely without the pressure term as with it, 1.433 against
  1.435, though its spread now stands within a factor of two of Earth's 0.853 (armed). Where the
  interiors rain is set more by the boundary layer's own return and climb than by the free
  troposphere's wind. Not traced. 2026-10-17, W2e.
- **The windward percentile on a wider planet (W2e, recorded).** `PlanetWidthRainTest` reads the
  land's 99.5th percentile on the 24,000 km planet at 2.05 times the stock 12,000 km planet's against
  a bar of 1.55, the stock seeds' own spread. The wide planet is no wetter than on 6d5257e2 (3,221,
  5,011 and 2,804 mm against 4,766, 4,114 and 3,009 on seeds 42, 969495 and 7 at 256 rows); the stock
  planet's wettest land is drier, seed 969495's 3,613 mm gone to 1,844 with its wet spot, and the
  three seeds stand closer together, so the bar fell from 2.55. From half to twice the width the
  percentile moves 1.7 times where it moved 2.6; the land's mean holds (0.74 and 1.63 times on
  6d5257e2, 1.12 and 1.68 now, bar 3.36). The windward coasts' rain still grows with the planet:
  the Hadley cells narrow on the wider planet (A1-6b). 2026-10-17, W2e.
- **Grid convergence (W2e, measured, holds).** On seed 42 the land rains 756 mm at 512 rows and 763
  at 1,024 (x1.009) and desert covers 6.8% and 7.6% of the land (`RainPlacementEarthTest`'s
  cross-grid clause, bars 5% and two points; the ungated climb grew 11 to 15% between the grids
  before W2e). The climb reads the ground smoothed to 15 km, a length on the ground, so a finer grid
  resolves the same slopes. 2026-10-17, W2e.
- **The two layers' march and the deep tiers' heaps (W2e, W2f).** W2e's march cost twice W2d's
  climate (a world 129 s against 80, its four climate runs 91 s in 64 laps against 38 s in 38) and
  held half a gigabyte more at 1,024 rows. W2f brings it to a world of 87 s and climate runs of
  49.6 s in 46 laps, a lap's march 657 ms (W2d: 540) beside an atmosphere of 252 ms a lap, and the
  climate's live heap over the world from 2.26 GB to 1.69 on seed 42 (W2d: 1.46); the ledger row
  W2f has the measures. What W2f did not bring back: the 46 laps against 38 (the entry "The march
  settles in more laps than W2d's"); the lap's march itself, which at 657 ms is bound by the machine's cores (the row pieces' scaling
  flattens from 680 ms in eight to 650 in twelve and 676 in sixteen); and the heaps. The deep worldgen tier's four 3.5 GB workers lose five tests in three classes to the heap (`GlacialBasinShapeTest`, `RealmIdRangeTest`, `StraightRunTest`; W2e: nine in six classes) and, at 4 GB each, two in two (`RealmIdRangeTest`, `StraightRunTest`), every one of which passes alone at 3.5 GB: a worker that has run other classes keeps their worlds, 0.37 to 0.48 GB live for each of 1,024 rows, beside the climate's 1.69 GB over its world, so what it needs is more than 4 GB (not measured above that: four workers over 4 GB do not fit the machine's free memory beside the rest of the tier). The deep desktop tier's 3 GB worker runs out of heap in `WorldLinkDesktopTest`, which passes alone; at 4 GB the whole tier of 24 tests passes. The deep drawing tier's `EarthSizeGeometryReport`, which W2e could not run in its 2 GB heap even alone, passes. The remedies still
  open, in order of reach: the banks (five double arrays a season, kept whole because a bank can hold
  a rounding residual anywhere; a bank kept apart from its residuals would be sparse like the sent
  parcels; not tried); the graphics path, whose kernel form the arithmetic keeps; or the budget itself, which
  is the maintainer's. 2026-10-17, W2e; 2026-10-18, W2f.
- **The sea from the equator to 40 degrees still stands under Earth's (W2c, two causes fixed, the
  rest measured).** W2c gave the slab's water Kara's air-sea difference and the ITCZ's cloud its
  longwave (`EnergyBalance.SEA_OVER_MARINE_AIR_C`, `ITCZ_CLOUD_SHORTWAVE_OVER_LONGWAVE`): between
  10 S and 10 N the energy balance's sea moved from 25.8 to 27.05 C against the 1971-2000
  optimum-interpolation climatology's 27.64, and on Earth's land the pooled bands 10-20, 20-30 and
  30-40 stand 1.1, 1.5 and 1.2 C under it, outside half the difference between Earth's two
  hemispheres (`EnergyBalanceTest`, `SeaSurfaceEarthTest`, recorded), while 40-60 sits on it. The
  marine air over the tropical sea is 26.3 against Earth's 26.9 (the climatology less Kara's
  0.78), so the moisture march's column gained 0.4 to 0.5 mm, not the 2.1 to 2.8 a sea and air
  warmed 1.8 C gave W2b. Measured alone on seeds 42, 969495 and 7 at 512 rows and on Earth's land:
  neither the summer mixed layer (+0.01 C) nor the currents' anomaly (its mean over the band within
  0.01 C of zero, by construction) moves the band; the tropical diffusivity moves it (x0.8 +1.3 C,
  x1.2 -1.0 C) but also the high latitudes (the cold-season ice edge 3 degrees further equatorward
  at x0.8), and the model already carries less heat poleward than Trenberth and Caron's radiation
  requires (5.37 PW at its peaks against 5.79 and 5.66, x0.94, recorded): a tropics that exported
  more at the same temperature would be both warmer and nearer the transport, which is a top of
  atmosphere budget the model gets wrong in the low latitudes. Not the longwave's shape alone: the
  zonal-mean outgoing longwave of NOAA's interpolated climatology (1991-2020), imposed on the law as
  its residual, moves the equator only +0.2 C and lowers the transport to 4.96 PW, so the shortwave
  or the transport's closure is in it. Read CERES's zonal top-of-atmosphere fluxes (absorbed and
  outgoing, all-sky and clear) against the model's band by band before changing either; the
  diffusivity's two numbers were swept against the unsourced profile `EnergyBalanceTest` held before
  W2c (the ledger, W1), and the transport over Earth's observed sea-surface gradient implies about
  1.2 at 20 degrees and 0.85 at 30 against the model's 0.84 and 0.80. 2026-10-17, W2c.
- **The planet's mean stands under Earth's on two standard worlds (W2c, measured, not fixed).** The
  annual temperature at the ground by area reads 12.80, 13.70, 12.85 and 13.84 C on seeds 7, 42,
  1234 and 99 at 512 rows against Jones and others' 14.0 (hemispheres 14.6 and 13.4), 12.94, 13.78,
  12.92 and 13.92 on 9ff725c9 (`SeaSurfaceEarthTest`, recorded). The energy balance is a sea-level
  model whose planet reads 15.4 C on Earth's land; Earth's 14.0 is at its ground, so the gap is the
  land's height times the lapse rate on each world, and seeds 7 and 1234 carry more of it. Not
  measured: each world's land share and mean height against Earth's. 2026-10-17, W2c.
- **Clauses W2c's sea and cloud moved (recorded).** The pooled ice share of land on the snow
  balance's seeds rose from 22.79% to 24.39% against Earth's 10.1 (`SnowBalanceTest`): the ITCZ
  cloud's longwave taken back out of the law's global mean costs the extratropics 2.1 W/m2, 0.4 to
  0.5 C at 50 to 70 degrees on Earth's land, and seed 7's marginal band then falls under the
  thousand cells its claim needs, as seed 99's had, so two seeds carry one against three. July's
  convergence line stands 7.4 degrees inland pooled against Earth's 7.8, seed 7's over land at 16.1 N
  (`LocalCirculationEarthTest`). The polar wind's control passes on the synthetic continent, 1.73
  against 2.39 m/s (`PressureWindPoleTest`). In the drawing, 283 drawn courses end in narrow sea
  with no seaward step against W2b's 187 (`DrawnRiverMouthTest`), 34 cells of seed 969495 draw less
  green under more cover (`SatelliteStyleTest`, 26), and a steppe stands 15% of the way from the
  desert to the forest in the Scroll style (`ClimateTintTest`, 19%). The pooled largest drowned
  basin stands 1.74 times the Caspian's share, seed 99's interior drowned over 2.2% of its land
  (`OutletIncisionTest`, armed at W2b), and no seed starts with a lake over the Caspian's share, so
  the outlet is not seen taking one down; seed 59758's largest lake at 1,024 rows stands 4.89 times
  the Caspian's share, the pool over two seeds and three grids 1.34 (`OutletResolutionTest`, armed
  at A1-6c). None traced. 2026-10-17, W2c.
- **The subtropical sea evaporates under Earth's (W2b, measured, not fixed).** The march's sea
  evaporates 1,000-1,080 mm at 20-30 degrees against about 1,800 over the subtropical latitudes (Yu
  2007, OAFlux), under a scalar wind of 6.1-6.5 m/s where 10-20 degrees has 7.8-8.1. Diagnose after
  the sea's temperature is corrected, reading the wind, the air's humidity (the bulk formula reads
  Dai's marine 0.775 everywhere, not the column's) and the stability together; a transient wind
  raised for it moves the transport too. 2026-10-16, W2b.
- **Earth's land rain by ten-degree band was not read (W2b).** `WaterColumnEarthTest` holds the land
  within 40 degrees to GPCP version 2.3's 2.81 mm a day (Adler and others 2018, Table 4) and prints
  the ten-degree bands beside it: the land-only zonal means are drawn in the papers read, not
  tabulated, and the gridded monthly product would have to be read to hold each band. Nor were the
  atmosphere's water over land and over sea read from a climatology; the planet's 24.7 mm is the only
  figure held. 2026-10-16, W2b.
- **The column law over land and outside the tropics is assumed (W2b).** Bretherton, Peters and
  Back's relation is the tropical oceans' (a microwave retrieval that holds only over the sea);
  W2b rains every column by it. Read a relation between column humidity and rain over tropical land
  and in the extratropics before calibrating the land's rain further. 2026-10-16, W2b.
- **The climb's condensation reads the moist adiabat at sea-level pressure (W2b).**
  `ColumnWater.upliftCondensationKgPerM3` takes Smith and Barstad's `C_w` at the standard sea level
  whatever the ground; the saturated column now starts at the ground's pressure. Small (the moist
  lapse rate at 70 kPa is a few percent under the sea level's at the same temperature). 2026-10-16, W2b. **Gone at
  W2e**: the climb's yield is the boundary layer's own, climbed from its condensation level's
  pressure up the moist adiabat (`ColumnWater.boundaryLayerLiftYield`). 2026-10-17, W2e.
- **Courses stop in narrow sea the seaward route does not carry on (W2b, recorded).** On W2b's ground
  `DrawnRiverMouthTest` finds 187 drawn courses over the standard worlds at 512 rows that end on a
  narrow-sea cell with no seaward step (seed 42: 8 at Earth's density and 57 at every course, the
  rest of its 10 and 62 on the ice sheet with no flow target; seed 99: 5 and 110), where RM1's ground
  had none: the passages the sea channels open are not all joined to the sea the map draws. Not
  traced. 2026-10-16, W2b.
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
- **The geometry census on W2d's ground (recorded, not traced).** At 512 rows the known entries go
  from five holding seven instances to six holding ten: seed 7's terrain crease at (900,21) and its
  isohyet's aligned side at (928,3) are gone, and a polar isohyet facet at (861,2) stands in their
  place; seed 42's ice surface holds a second arc at (650,493) and seed 99's a fourth at (706,492);
  new are an arc in seed 1234's terrain contours at (1022,471), at the map's seam, and a 70-step
  biome edge along the grid on seed 99 at (226,74), 64 degrees north. The ice and the polar rows are
  where the rain's small changes move a threshold; the biome edge wants its own look. 2026-10-17, W2d.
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
- **The geometry census on W2b's ground.** 138 known entries and 412 instances where main had 137 and
  413: seed 7's ice-surface arc is gone and the two isohyet entries along seeds 7's and 1234's
  edge rows hold one instance each where they held two; new are a crease in seed 42's terrain
  contours at (246,196) and an arc on seed 1234's ice surface at (124,492). Not traced. 2026-10-16, W2b.
- **The ocean's ITCZ rains under Earth's, on the equator's side of its convergence (F1).** On F1's
  worlds at 1,024 rows the open sea's July-half convergence line, where its mean meridional wind
  turns, stands at 8.9, 9.4 and 10.1 N on seeds 42, 969495 and 7, Earth's 9 N (Schneider, Bischoff
  and Haug 2014), but its wettest row stands at 4.0 N, 5.0 N and 1.0 S at 5.4 to 6.4 mm a day,
  against A1-6c's 10.3, 9.8 and 12.6 N at 17 to 22 mm a day; TRMM's ocean zonal mean in July to
  September peaks near 8.6 mm a day at 9 N (Adam, Bischoff and Schneider 2016, their Fig. 1, read off
  the figure). The everyday tier's wettest two degrees of ocean pool x0.58 GPCP's
  (`RainAgainstEarthTest`, recorded) where A1-6c's pooled x0.91. Two causes, each measured by
  switching it alone on A1-6c's worlds: over the open sea the sector's heating is the marine column's
  warmest latitude, 2.6 to 5.6 N in the July half, which no cross-equatorial ocean transport carries
  north as the Atlantic's overturning does Earth's; and the water travels on the column's
  vapor-weighted wind, whose meridional part is 0.36 of the boundary layer's inflow, so the moist
  inflow rains on the column's humidity before it reaches the line. With the circulation by longitude
  alone the July ocean's wettest row stood at 7.5, 5.0 and 0.4 S; with the column's wind alone at
  10.1, 9.4 and 12.2 N. Not traced further. 2026-10-12, F1.
- **The half's rain before the blur steps along a row by its own grain (F1).**
  `LocalCirculationEarthTest`'s step clause, recorded: across a row boundary of the equatorial
  continent within the latitudes the ITCZ can take, the half's unblurred rain may change by Earth's
  steepest gradient across the rain belt's edge, x1.043 a row (the Sahel's 700 to 165 mm over six
  degrees), and changes by x1.22 to x1.67 at its largest (A1-6c's tree x1.42 to x1.87, the largest
  seed 42's July at 12.9 N, where the meridional wind turned on one row). The line no longer steps:
  the largest are the ground's own climb, cell by cell, and the continent's rows change by x1.05 to
  x1.09 in their median over the span, Earth's whole per-row gradient. A bar for the field before the
  blur wants Earth's own rain at the grid's cell, TRMM's at 0.25 degrees, read over a continent's
  rows. 2026-10-12, F1.
- **The fronts along a row after the circulation by longitude (F1, rule 13).** The longest straight
  front reads 1,137, 1,250 and 1,109 km on seeds 42, 969495 and 7 at 1,024 rows (A1-6c 2,116, 2,133
  and 3,348; bar 600; `RainGeometryTest`, re-recorded). Seed 42's lies at 26.6 S along an east-west
  peninsula whose length the front follows, wet against the dry sea north of it and the drier
  mainland south, where A1-6c's tree drew shorter runs. The others are not traced. The cells'
  edges are still the zonal circulation's, where baroclinic eddies take over, so the descent at each
  edge is row-uniform; edges by longitude, from the sector's own temperature gradient, are the next
  step that would bend them. 2026-10-12, F1.
- **The air above the boundary layer blows the circulation's zonal wind (F1).** The column's
  vapor-weighted wind (`BoundaryLayer.columnWindMps`) holds the circulation's zonal wind up through
  every level above the boundary layer, with the waves' own departures, because the model carries no
  zonal mean of its own aloft but Jablonowski and Williamson's prescribed jets, whose lowest levels
  blow westerly where the trades blow easterly. The trades weaken and the westerlies strengthen with
  height on Earth; a thermal-wind profile from the energy balance's gradient, held by the
  angular-momentum-conserving wind in the deep tropics, is what would replace it. 2026-10-12, F1. Since W2e
  it is the free troposphere's own wind (`BoundaryLayer.freeTroposphereWindMps`), the boundary
  layer's water travelling on the surface wind. 2026-10-17, W2e.
- **The land rains more after the column's wind (F1).** Pooled over seeds 42, 969495 and 7 at 1,024
  rows the land takes 1,046 mm against A1-6c's 1,026 (Earth 756), seed 42 1,154 against 1,242 and the
  others more, 1,030 against 940 and 954 against 895; the sea 749 against 745 (Earth 1,032). On
  A1-6c's worlds under the circulation by longitude, the column's meridional part alone moved the
  pooled land to 1,042 mm and its zonal part alone to 986: the moist inflow that rained at the
  convergence line now rains on its way. Not traced further. 2026-10-12, F1.
- **A citation behind the march's holdable share (F1).** `MoistureMarch.HOLDABLE_SHARE`'s comment
  gives water vapor's scale height as "a shipboard survey of 1984 read 1.9 to 2.5 ... as Otarola and
  others 2011 report it". Otarola, Querel and Kerber (2011, arXiv:1103.3025, read) report the
  scale height from Antofagasta's 194 soundings of 2005, 1.5 to 2.3 km, and Armazones's median, 1.7 km,
  and name no shipboard survey. The figure stands; its source is to be found or the comment re-sourced
  (F1's column wind reads Kanemaru and Masunaga's AIRS figure, `BoundaryLayer.VAPOR_SCALE_HEIGHT_M`).
  2026-10-12, F1. **Gone at W2e**: the cap is the boundary layer's surface air's
  saturation and `HOLDABLE_SHARE` is deleted. 2026-10-17, W2e.
- **The circulation by longitude's per-cell work (F1, the graphics rule).** Each half's belts are
  built on every cell once a climate run and once an ocean round (`LocalCirculation.belts`, in
  parallel on the processor), and each lap carries the column's wind's two eddy fields up to the map
  through the remap's double Fourier series, 48 ms a lap for both halves at 1,024 rows; the carrying
  rides the remap's seam (`AtmosphereAccelerator.toGround`), unwired for the reason the A1-2 row
  gives. `BoundaryLayerCostTest`'s per-cell share of a world now counts the column's wind: 7% and 9%
  on two runs where the clause allows 1%, re-recorded at 9% from 6%; c113b8e2's own tree read 9% on
  the same machine that day against its recorded 6%, so the signature reads the machine's speed as
  much as the work. The device path for the loop's per-cell work, the
  belts with it, waits on the fields kept on the card between laps. 2026-10-12, F1.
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
- **The 512 census after F1 (rule 13).** `GeometryGuardTest` records five known entries and seven
  instances on the four standard worlds against A1-6c's ten and seventeen: gone are the right angle at
  (327,255) on seed 7 that three layers read, the crease in seed 7's lakes, the isohyets along seed
  42's first row and seed 1234's isohyet facets; seed 7's and seed 1234's isohyets along their polar
  rows fall from three and four instances to two each; new is an arc in seed 99's terrain contours at
  (156,30), beside the ice surface's arc at (156,29) that moved there. Not traced. 2026-10-12, F1.
- **The rain on the polar rows is the ground's relief round a pole, not the march or the wind
  (A1-6c, rule 13).** Traced on A1-6b's seed 969495 at 1,024 rows, whose south polar rows rain 1,007
  mm against 113 at 83 S: 90 to 95% of it is condensate, condensed where the wind round the polar
  rings crosses the ground's steps (on the last row, rain of up to 3 million mm in single cells at
  columns 861 and 1,955, where the ground rises from 1,137 to 3,714 m within twelve columns, about
  360 m of ground), and the rain's blur, wider there than the ring, lays it round the whole row.
  Neither suspect was the cause on the standard worlds. The surface wind's zonal mean does blow
  toward the pole there (0.1 to 0.27 m/s, the land's drag and the sea's turning one wave-1 flow
  across the pole by different amounts), but averaging the drag over 64 km on the ground left the
  last row at 985 mm; and the march did hold a polar defect, fixed (the next entry), which moved the
  standard worlds by under 1%. With the climb and the air's temperature both made uniform round the
  polar caps for a probe, seed 7's last row at 512 rows fell from 572 to 102 mm: the condensation is
  the air's cooling as it rises over the ground's relief there, read cell by cell. The ground near a
  pole holds the planet's whole range of relief round rings tens of kilometers round (seed 969495's
  last row spans 0 to 4,962 m, as its row 100 spans 0 to 4,668), because the terrain is generated on
  the grid's columns, which converge there; the climate reads it faithfully. Reading the ground over
  a footprint as wide as a row is tall did not clear it either (1,009 mm), since the relief round the
  ring is real at that scale too. The cause is the terrain stage's (rule 14); the census's three
  isohyet entries along the polar rows stand. 2026-10-12, A1-6c.
- **The march's water where the zonal wind parts (A1-6c).** Fixed: a cell's column water is now its
  parcel over the speed through its downwind face, not its center's (`MoistureMarch`, the leaving
  speed). Under a wind turning as a rigid body about an axis through the equator, which crosses both
  poles and converges nowhere, the polar rows at 256 rows rained 2,959 mm against the mean's 710 and
  single cells beside the meridian the wind runs up 580,426 mm; now 789 to 801 against 843
  (`MoistureMarchPoleTest`). What is left: at the divergence line's own cells the rain stands about a
  third under their neighbors' (313 against 468 mm), since the march still marches each row along
  its own sweep; and with the axis at 45 degrees the polar rows stand 4% over the mean where the
  equator's stand at it. 2026-10-12, A1-6c.
- **The cold tongue under the closed loop (A1-6c).** The sea and the dry atmosphere are now solved
  in rounds, the shallow heating reading the anomaly (`OceanStage`). The loop's gain is about a
  tenth: the first feedback round moves the anomaly by 6.6 to 9.7% of its size, the next by 0.7 to
  1.6%, and the equator's contrast moves from 0.10, 0.15 and 0.05 C to 0.12, 0.18 and 0.06 C on
  seeds 42, 969495 and 7 at 1,024 rows. The cause of the weak tongue is not the upwelling: on the
  standard worlds the solve grid's equator rows rise at 0.72 to 0.86 of the zonal stress's damped
  Ekman figure (the 0.28 `OceanUpwellingTest` records is the belts' aquaplanet, 0.32 now), the rest
  the convergence of the two halves' meridional stress, 0.15 to 0.27 m a day against 1.1 to 1.26.
  It is the thermocline's depth: the basins' -0.022 N/m² over 6,000 to 10,000 km tilts the
  equatorial thermocline from its 150 m mean to only 130 to 135 m in the east, short of the 100 m
  the upwelling draws from, so the east's rising water is the warm layer's own (a deep share of 0.06
  where the Pacific's -0.040 over 17,800 km gives 0.74). The tilt that would raise it is the Walker
  circulation's, driven on Earth by the warm pool's convection, and the ocean's stress reads no latent
  heat (the next entry). 2026-10-12, A1-6c.
- **The ocean's stress reads no latent heat (A1-6c).** The ocean's rounds solve the dry atmosphere
  over the anomaly, so the sea's warmth reaches its own wind only through the shallow heating: the
  warm pool's convection, the monsoons' and the ITCZ's latent heat, which on Earth make the Walker
  cell and most of the trades' east-west structure, do not. Closing that loop means a climate run
  inside the ocean's rounds, 17 to 20 s a world at 1,024 rows. 2026-10-12, A1-6c.
- **The summer mixed layer at 60 degrees is thinner than Earth's (A1-6c).** Kraus and Turner's depth
  under the global mean wind over the ocean stands 16 to 18 m at 60 degrees through the summer, so on
  Earth's land fraction the water swings 13.2 C at 50 to 60 degrees against Earth's 5 to 8, its
  warmest month 9.2 C at 60 against 5.5, and the land only 2.80 times the water (all recorded in
  `EnergyBalanceTest`). Earth's pooled zonal mean at 60 is mostly the Southern Ocean's, whose summer
  layer stays deep under the westerlies and over its upwelled water, where the energy balance has
  one wind for every latitude and no water beneath its slab. Deepening the winter layer to 75, 100
  or 150 m moved the swing by under 1 C, since the slices the summer leaves behind hold the late
  winter's water. 2026-10-12, A1-6c.
- **The winter mixed layer is the slab's fifty meters (A1-6c).** Kraus and Turner's balance sets the
  summer layer; in winter the layer convects down to the depth the seasonal cycle stirs and no
  further, where Earth's winter layers reach 400 m in the Gulf Stream and the Kuroshio and 600 m in
  the Southern Ocean's Indian and Pacific sectors (Holte and others 2017, read). A one-column slab
  has no stratification beneath it to stop the convection, so the winter depth is a closure; it
  waits for an ocean with a thermocline under its mixed layer. 2026-10-12, A1-6c.
- **Seed 42's lake field at 55 to 65 S is the erosion's ground (A1-6c, traced).** On A1-6b's seed 42
  at 1,024 rows, 11.4% of the land at 55 to 65 S holds lakes (5.0% at 45 to 55 S, 1.7% at 55 to 65
  N). A priority flood of the erosion stage's own height from the sea finds 20.7% of the land there in
  closed depressions, mean depth 0.0095 of the relief, against 2.2 to 7.5% at the other high
  latitudes and 2.8% in the tropics; the sea stage deepens them threefold (22.4%, mean 0.028) and cuts
  1.7% of the land, 7.6% of it under ice. So the hollows are the erosion's, left by its provisional
  climates' rain on that ground (677 mm a year there), and the ice deepens what the erosion left; the
  rivers' water balance fills about half. Not traced into the erosion. 2026-10-12, A1-6c.
- **Two of seed 1234's basins are handed far more rain than reaches them (A1-6c).** On A1-6c's ground
  at 512 rows, `LakeBodyTest` finds a basin of 8 cells handed 714.99 times the rain reaching it
  (175 against 0.245 mm-cells) and one of 35 cells 163.69 times, in dry country, far past the float's
  last places at the map's largest runoff: the basins' own accounting, as A1-1's 59-cell basin was.
  Recorded, not traced. 2026-10-12, A1-6c.
- **The closed air-sea loop costs a world 13% (A1-6c).** `BoundaryLayerCostTest` on seed 7 at 1,024
  rows, measured back to back on one machine: 73.6 s a world against A1-6b's head's 64.9 s (82.9
  against 72.1 in the test's second world), over the 69 s A1-6b's ledger gives. The climate runs
  take 34.1 s against 30.3: 43 laps against 40, the march's lap 400 to 405 ms against 373 to 384.
  The rest, 4.9 s, is the ocean's rounds, four on that world, each solving the dry atmosphere over
  the anomaly and the sea again from where the last round left it; a round's sea solve already has
  the graphics path (`OceanStage.deviceRound`), the atmosphere's per-cell share is 0.31% of a world.
  Not cut. 2026-10-12, A1-6c.
- **The 512 census after A1-6c (rule 13).** `GeometryGuardTest` records ten known entries and
  seventeen instances on the four standard worlds against A1-6b's four and thirteen: new are a right
  angle at (327,255) in seed 7, one cell read alike by its ice-sheet ground, its ice carving and its
  peoples' borders; a crease in seed 7's lakes at (945,4); isohyets straight along seed 42's first
  row; arcs on the ice surface of seed 99 at (251,50); and seed 1234's isohyets along its polar rows
  one instance more. Seed 7's ice-surface arcs fell from four to one. The polar isohyets are the
  ground's relief round a pole (the first entry); the right angle and the crease are not traced.
  2026-10-12, A1-6c.
- **Openings in seed 7's perennial pack near 85 N (A1-6c).** The biome render of seed 7 at 1,024
  rows shows three patches of open sea inside the northern pack at 84 to 86 N, the largest about
  200 km across and 300 km down on the ground, where A1-6b's pack was closed; seeds 42 and 969495
  show none. The pack is the sea surface frozen through its own warmest half-year
  (`ClimateStage.seaIceMask`), and the summer mixed layer is now Kraus and Turner's thin one, so the
  summer half's water near the pole stands nearer the freezing point and the currents' anomaly can
  lift a patch over it. Not traced; Earth's Arctic pack at that latitude is perennial. 2026-10-12,
  A1-6c.
- **What the closed air-sea loop moved in the deep tier (A1-6c).** Recorded, each a consequence of
  the sea evaporating nearer Earth's and of the atmosphere reading the sea's anomaly, none traced
  further. The shipped march's wettest two degrees of open ocean within 20 degrees stand at 3,345 mm
  at 512 rows, 1.14 times GPCP's 2,922, and the convergence closure, which would take a tenth of it,
  stands nearer (2,983; `MoistureBudgetTest`); it stays off, since the ascent already condenses that
  convergence. Seed 969495's northern winter ridge stands at 24.9 degrees, a row inside the bar's
  25, and seed 42's southern jet moves from 40.7 to 50.7 degrees between its winter and its summer,
  just past the ten allowed (`MeanCirculationEarthTest`). The bare-ground control of the channel
  heads no longer fails: on the wetter land its pooled curve is flat from the semi-arid class up
  (0.0209, 0.0209 and 0.0207 per kilometer), so it peaks in the dry subhumid and falls on the wet
  side by a hundredth, and the clauses it guards are met by the land's spread rather than by the
  cover term (`ChannelInitiationControlTest`). The summer contrast across the west coasts stands
  at 0.41 of Earth's, from 0.46 (`CoastContrastTest`). 2026-10-12, A1-6c.
- **The seasonal circulation against Earth (A1-6b).** `MeanCirculationEarthTest` on seeds 42,
  969495 and 7 at 1,024 rows: the ridges (July 32.4 to 33.7 N and 25.8 to 27.3 S, January 25.6 to
  27.0 N and 30.7 to 34.7 S), the ITCZ's seasonal range (18.3 to 22.3 degrees) and the eddy-driven
  jet (41.2 to 49.8 degrees, poleward in summer) stand inside Earth's and are armed. Three clauses
  are recorded. *The ITCZ in the half about January* stands at 8.5, 9.6 and 11.0 S, south of the
  monsoon sector's 8 S that bounds Earth's (the July half's 9.6 to 11.3 N passes). *The cells'
  asymmetry*: the winter cell's lower branch carries 1.7 to 2.4 times the summer cell's in every
  half, under the three asked and Earth's about five; the summer cells reach far poleward (to 30.7
  to 34.9 degrees, where the troposphere turns baroclinically unstable) and carry 6.8e10 to 1.1e11
  kg/s where the winter cells carry 1.6e11 to 1.9e11. *The closed highs*: no closed high over the
  summer hemisphere's sea on 969495 in either half nor on 7 in July; 42's July highs stand at 35.4
  and 36.6 N at basin positions 0.95 and 0.96, Earth's place. 2026-10-11, A1-6b.
- **The year's ocean rain is a double ITCZ (A1-6b).** The ITCZ stands near 10 degrees in the
  summer hemisphere in each half, so the year's zonal-mean ocean rain peaks twice, at 9 to 11 N and
  9 to 11 S (2,500 to 2,800 mm), with 185 to 291 mm at the equator between them
  (`RainAgainstEarthTest`'s profiles at 512 rows), where Earth's annual ITCZ is one band north of the
  equator. Over land the same shows as zonal stripes: seed 42's equatorial continent at 1,024 rows
  is wet at about 10 N and 10 S and drier between, each band's edge running along a row for up to
  2,000 km (the next entry). The rising branch stands at the supercritical extent, 11.3 to 13.7
  degrees, and the ascent is narrow about it; whether the equator's own ascent, or the march's
  concentration of rain into the strongest ascent, is short is not traced. 2026-10-11, A1-6b.
  **At A1-6c**, the sea and the air solved together, the year's ocean rain at 1,024 rows peaks at
  7.8, 8.6 and 9.8 mm a day at 9, 11 and 13 N on seeds 42, 969495 and 7 and at 8.0, 8.0 and 6.2 at
  9, 11 and 11 S, 0.97, 1.08 and 1.58 to one against GPCP's 8 at 7 N and 4 at 8 S (2.0), with 0.7 to
  0.9 mm a day on the equator: the loop's gain of a tenth (the entry "The cold tongue under the
  closed loop") does not move the rain onto one ITCZ, and nothing in a world of no hemispheric
  preference asks it to (`AirSeaEarthTest`, recorded). 2026-10-12, A1-6c.
- **Fronts along a row at the ITCZ's edges (A1-6b, rule 13).** `RainGeometryTest`'s longest
  straight front now stands at the tropics' edge, 1,984 km at 12.9 N on 42, 1,468 km at 13.1 N on
  969495 and 3,069 km at 14.5 N on 7 (A1-6a's 2,471 at 34.4 S, 1,402 at 62.8 N and 1,499 at 5.9 N):
  the July half's rain ends along the poleward edge of its rising branch. Recorded. 2026-10-11, A1-6b.
- **The rain still ends along a row at the polar front (A1-6b, rule 13).** The front now moves with
  each half's jet (seed 42's at 62.4 N and 56.4 S in July) and the march carries water across the
  wind's reversal, and the longest straight front at 55 to 70 degrees fell from A1-6a's 1,123 km at
  57.6 S, 1,402 at 62.8 N and 981 at 61.8 N to 904 km at 63.9 S, 694 at 67.1 N and 680 at 63.5 N,
  still over the 600 km bar (`RainGeometryTest`, recorded). Not traced further. 2026-10-11, A1-6b.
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
- **The equator's trades are weak under the circulation (A1-6b).** The boundary layer's zonal
  momentum march starts each cell from rest at its edge and carries the air across the equator,
  where it turns westerly, so the zonal-mean easterly at the equator is weak: the cold tongue's
  east-west contrast is 0.05 to 0.10 C, against the 0.74 to 1.44 C its basins' trades ask
  (`ColdWaterPlacementTest`, A1-6a's 1.07 to 1.83 of 2.86 to 5.43); the equator's rows rise at 0.28
  of the trades' damped Ekman divergence (`OceanUpwellingTest`); and under the circulation alone the
  trades' band flows east at 0.002 to 0.008 m/s, in the north on seeds 7, 1234 and 99 and in the
  south on 1234 (`OceanCurrentTest`). All
  recorded. 2026-10-11, A1-6b. **At A1-6c** the zonal-mean easterly is not the shortfall: on the
  standard worlds the equator's rows rise at 0.72 to 0.86 of the damped Ekman divergence of their own
  zonal stress, the 0.28 being the belts' aquaplanet's (0.32 now); the weak tongue is the
  thermocline's depth (the entry "The cold tongue under the closed loop"). 2026-10-12, A1-6c.
- **The boundary layer's two convergences part in the subtropics (A1-6b).** `BoundaryLayerTest`'s
  one-layer clause reads seed 99's January half at 5 to 35 degrees outside its bar under the seasonal
  circulation; recorded, not traced. 2026-10-11, A1-6b.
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
- **The acceleration saves no laps once the sweeps are held (A1-6b).** `AtmosphereCouplingTest`:
  the plain relaxed iteration settles all four worlds in 43 laps against the accelerated loop's 44,
  its feedback 0.59 to 0.63. Whether to keep Anderson's step is a decision; recorded.
  2026-10-11, A1-6b.
- **A cell whose moist wind turns against the dry wind's sweep is carried as calm (A1-6b).** The
  march holds every cell in the sweep the dry atmosphere's zonal wind gives it
  (`MoistureMarch`, "The sweeps are held"), so where the latent heating reverses the zonal wind, a
  monsoon's westerly in a dry easterly, the cell's zonal flux is the march's least speed. How many
  cells that is, and how much rain it moves, is not measured. 2026-10-11, A1-6b.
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
- **The wave model's basic state keeps westerlies at the ground in the tropics in both halves
  (A1-6a).** `ZonalBasicState.jablonowskiWilliamson` blows westerly at every level and latitude,
  where the half-years' zonal-mean surface wind (`HadleyCirculation`) is easterly in the trades.
  Not corrected here, for two reasons. No seasonal state's vertical structure was read: the
  circulation gives the surface wind and the jets above are Jablonowski and Williamson's, and
  joining the two needs the depth of the trades and of the monsoon westerlies, which no source read
  states. And a basic state per half is a factorization per half: two sets of every wave's factors,
  1.4 GB kept at eight levels against the 700 MB the application keeps today, and a second 233 ms
  factoring a climate run. It waits for the chunk that makes the jets the energy balance's own.
  2026-10-11, A1-6a.
- **A rift drawn as a straight line down seed 42's southern continent (A1-6a, rule 13).** M1's
  atlas of seed 42 at 1,024 rows shows a nearly straight north-south line from about 30 S to 85 S
  near column 1,400. It is a continental rift (`BoundaryClass.CONTINENTAL_RIFT`) on a plate
  boundary that drifts only from column 1,396 to 1,438 over rows 696 to 990, about 5,900 km on a
  bearing within five degrees of the meridian: the plates' height steps by 0.04 to 0.08 of the
  field across it on every row, the eroded relief keeps the step, and a trunk river of about
  950,000 cells of catchment runs down the valley beside it. The cause is the plate stage, the
  partition's straight edge with the rift's profile laid along it; the climate draws nothing of it.
  2026-10-11, A1-6a.
- **Only the erosion's halfway weather starts warm (A1-6a).** A climate run started where the
  run before it settled (`ClimateStage.WarmStart`) takes fewer laps, but settles within the loop's
  own spread of a cold start, about two percent of the rain's root mean square, not to its bits.
  Chained through the ice's provisional climate to the finished one, carried on the erosion's and
  the sea's results in memory, it took a world's four runs from A1-5's 13, 13, 9 and 13 laps to 10, 7, 6
  and 9 laps on seed 7 at 1,024 rows, but a world rebuilt as if read from a file
  (`IncrementalReuseTest`) or from a stored terrain (`TerrainSnapshotTest`) reran those climates
  cold and was no longer the world a fresh generation makes, so the chain stops inside the erosion
  stage, which always runs both of its climates. Saving the start with the stage results (the two
  halves' heating on the atmosphere's grid, the ground's return and the bank, about 34 MB a world
  at 1,024 rows) would let the chain run whole. 2026-10-11, A1-6a. **At A1-6b** the march's sweeps
  are held at the dry atmosphere's partition whatever the loop starts from, which a warm start's
  first lap would otherwise choose (`MoistureMarch`, "The sweeps are held"). 2026-10-11, A1-6b.
- **`GroundFiguresTest` fails on main at 4c7f3a4a.** Its case *no figure in the source is counted
  in cycles round the map or as a share of it* names `Shoreline.kt:179` (`:cartography`, G2's
  drawn coast), `width / PIECES_PER_SIGMA`, as dividing the grid. Seen on both everyday runs of
  `:worldgen:jvmTest` in WC1, which changed no generator or drawing code; whether the figure is a
  length on the ground the scan misreads or one in cells is not checked. 2026-10-10, WC1.
- **Two evictions at once may let go of more than the cap asks.** Each process lists the shared
  world cache, sums it and deletes from the oldest without a lock over the whole directory, so two
  stores that finish together can each delete for the same excess. It costs generations only, never
  a wrong or partial world; a lock over eviction would close it if it is ever seen. 2026-10-10, WC1.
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
- **The narrow sea is decided by a square window (G2).** `NarrowSea.mask` calls a sea cell open
  only where it lies in an all-sea block as many cells across and down as a pen's width needs, two
  by two on the Earth-sized planet's 512- and 1,024-row grids, which is a thresholded square window
  of the kind rule 13 names. At two cells the square and a disc differ by a cell's corners, and the
  geometry census sees no clause on the coast it shapes; a disc on the ground, or the Euclidean
  distance the shore distance already solves, would remove the rule's exception. 2026-10-09, G2.
- **The level-0 contour still inks the sea beside the coast (Audit III F-C4).** `Isobaths.ink`
  treats depth zero as a contour like any other, so 3,045 of 5,164 sea cells beside land on the
  gallery's world take contour ink past a tenth and the coast is drawn twice, the second time in
  the isobaths' cell staircase; `IsobathTest` keeps it as a known failure. Since G2 the coast's own
  ink reaches the sea cells beside the shore too, so the two inks lie on the same cells; the fix is
  still to start the contours at the first interval, in the shader's copy as well. Out of G2's
  scope, which was the census's clauses. 2026-10-09, G2.
- **The atlas overhaul: what the Earth-sized planet left for the realms, peoples and landmarks
  (K2).** K2 moved the default planet to Earth's 40,075 km and the geography with it; the atlas was
  out of its scope and was only kept from crashing or hanging. What the overhaul must revisit:
  - **Shares of the land that should be areas or discharges:** `NationsConfig.maxBasinShare` and
    `minBasinShare`, `CulturesConfig.maxRegionShare` and `minRegionShare`,
    `BasinRealms.MIN_ISLAND_REALM_SHARE`, the landmarks' spacing, `NationsConfig.riverBorderShare`
    (a share of the largest river's flow; a frontier river is big in cubic meters a second) and
    `NationStage.RIVERINE_FLOW_SHARE` (a share of the world's runoff; a settlement wants a
    discharge).
  - **The counts per world:** `nationCount`, `cultureCount` and `LandmarksConfig.count` are counts
    of a world, so on the Earth-sized planet a realm is an Earth continent's size: seed 42 at 1,024
    rows draws 15 realms, the largest 90 Mkm² and the median 6.6 (the probe at K2's head).
  - **The ranks:** `Atlas.IMPERIAL_KM2` (1.65 Mkm²) and `CITY_STATE_KM2` (0.41 Mkm²) were set as
    shares of the 12,000 km world, so on the Earth-sized planet nearly every realm is an empire and
    none a free city.
  - **D4 and D5 of the Earth-size audit:** `NationsConfig.reach` and `seedSpacing` are never read;
    realms fall under their own floor at Earth's size (C-42 had one of 670 km²), cause not isolated.
  - **The realm known failures:** `ClearStyleTest`'s realm fills under the margin, and
    `OceanCurrentTest`'s warm coasts, which read the realms' habitability.
  2026-10-08, K2.
- **The plate partition has one population where Earth has two (K2).** Bird's PB2002 model (2003)
  has 52 plates, 14 large and 38 small, and Morra, Seton, Quevedo and Müller (EPSL 373, 2013) find
  plate sizes on Earth fall in two populations, a few large plates and a power law of small ones;
  Sornette and Pisarenko (2003) fit the small ones' tail. The generator draws a warped Voronoi of
  fifteen seeds: seed 42's plates on the sphere run from 2.77 to 0.28 of the 34.1 Mkm² mean, where
  Earth's Pacific is 3.0 of it and its minor plates go down to 0.007. A partition that draws the
  large plates and then the small ones at their boundaries, by those distributions, is its own
  chunk, and moves every world. 2026-10-08, K2.
- **The disc relief window has no graphics-card path (K2).** `GlaciationStage.localRelief` takes
  the largest and smallest height within a disc on the ground (`ReliefWindowShape.DISC`, which
  replaced the octagon rule 13 bans), one half-width slide per distinct row folded down the column.
  Neither the octagon nor the disc ever had a device kernel; the project's rule asks for one behind
  the accelerator seam, held to the processor's answer cell for cell. 2026-10-08, K2.
- **A lake's evaporation is Thornthwaite's, which under-reads open water (K2).** K2's lakes take
  Budyko's share of their catchment's rain (`LakeWaterBalance.runoffShareOfRain`), which took seed
  42's largest lake at Earth's size from 2.79 Caspians to about one. What is left over a Caspian in
  square kilometers sits in closed basins on a dry equator (seed 42's largest, at 5.7 S, takes 311
  mm a year on it), and the water loses only Thornthwaite's potential evaporation, a land formula
  read off air temperature: 979 mm a year on that lake at 24 and 18 C, where an open water surface
  in that warmth loses more: Lake Victoria, at about the same temperature, some 1,500. Penman's combination equation, or a lake-evaporation
  figure on the ground, is the next step; the Caspian guards pass on the share of land without it.
  2026-10-08, K2. **Closed at C1b**: a lake loses Penman's open-water evaporation (1948, with the
  1956 wind function; McMahon and others 2013) from the climate's own air, and Thornthwaite is gone.
  What the lakes do on C1b's wetter land is the entry "The lakes on the wetter land".
- **The glacier strength is the square root of the catchment's share, where Bahr's scaling gives
  0.375 (K2).** `GlaciationStage`'s `strength`, which sets a trough's depth, half-width and ice
  thickness, is `sqrt(ice / fullCatchmentCells)`; a valley glacier's thickness grows with its
  area to the 0.375 under Bahr, Meier and Peckham's volume-area scaling (1997), which K2 cites for
  the catchments' areas. Moving the exponent moves every glaciated world. 2026-10-08, K2.
- **The drawing's constants and the site's figures were read off the 12,000 km planet (K2).** The
  guards that hold a drawing constant at the cell size it was set on build their worlds on
  `CalibrationPlanet`, the 12,000 km world with fourteen plates: the gallery (`TestWorlds`), the
  isobaths, the relief shading's floor, haze, ordinary ground and exaggeration, the river pen's
  span, the engraving's ink, the thermal aspect, the shelf contour, the comb guard and the
  boundary-pair profiles. Three of them are K2 known failures, since even that planet's ground
  moved with K2's figures (the exaggeration reads 41 where 37.5 is declared; the slope floor
  0.054 against 0.06; ordinary ground 0.9106 against 0.8963). Each wants re-deriving on the
  Earth-sized planet's 19.6 km cells, where the river pen is about one and a half pixels on the
  2,048-pixel sheet, and the site's figures with them. 2026-10-08, K2.
- **The everyday tier's 512 rows are 39 km cells on the Earth-sized planet (K2).** Guards whose
  figure is a few cells of ground read the grid there: `GroundTextureTest`'s drainage density
  (0.0067 km/km² against 0.0136 taken on 23 km cells), `GroundIsotropyTest`'s coastline, and the
  operators and figures K2 moved to the calibration planet: the ground's texture, read against a
  box 94 km in half-width, cannot tell the texture rule from the grid on 39 km cells, where the
  control with the rule off already reads inside the record. Whether the everyday tier should be 1,024 rows on
  the Earth-sized planet is a budget question. 2026-10-08, K2.
- ~~**The Earth-sized planet has half Earth's lowlands (K2).**~~ Answered by H1, 2026-10-10: the
  cause was where the sea stood on the platform, not the lowstand, the deltas or the margins. The
  crust was drawn for S2's submerged fifth and the platform floated at Earth's mean land elevation,
  so the land was the platform's whole hump, centred 600 to 700 m above the sea. With Earth's
  submerged share (0.29), the platform's freeboard (374 m) and the closed sags filled to their
  spill, seed 42 at 1,024 rows holds 24.2% of its land under 200 m, 26.2% at 200-500 m, 25.9% at
  500 m-1 km and 16.6% at 1-2 km (docs/DESIGN_LEDGER.md, H1). `HypsometryTest` holds the bands.
- **The platform still stands in the 500 m to 1 km band more than Earth's (H1).** Pooled over the
  standard worlds at 512 rows the band holds 0.276 of the land against ETOPO5's 0.196 and the 0.029
  Earth's continents allow a world of seven; at 1,024 rows seeds 42, 969495 and 7 read 0.259, 0.212
  and 0.283, which is Africa's figure rather than the world's. The other three bands are inside
  Earth's. Not isolated: the craton's tilt lifts the interior about 180 m above the mean column
  (with the tilt taken out the band reads 0.228 on seed 42), and the hydraulic rounds lower the
  platform by about 190 m in the few million years they stand for, where Earth's platforms have had
  hundreds of millions. `HypsometryTest` runs it as a known failure. 2026-10-10, H1.
- **The drowned crust lies in the interiors of the largest continents (H1).** With Earth's
  submerged share the sea drowns 29% of the continental crust, and on the Earth-sized planet's
  widest continents part of that is the open sags of the base relief more than 800 km from the
  crust's edge: 0.65, 0.45 and 0.36 of the drowned crust lies within 800 km of it on seeds 42, 7
  and 969495 at 1,024 rows (`GroundTextureTest`'s measure, on its own seeds at 512 rows, is recorded), against Earth's 0.80 (main read 0.67, 0.60 and 0.52 with a
  fifth drowned). The shallow water as a whole is Earth's (0.28 of the land's area under 500 m
  against ETOPO5's 0.25), so what is wrong is where it lies. Closed sags are filled to their spill
  since H1; a sag open to the sea by ground lower than its rim is not. Two causes are named and
  neither is H1's to change: the continents are whole Voronoi plates, compact where Earth's are
  ragged and fringed with microcontinents (the plate partition entry above), and nothing fills an
  open sag on a platform that floats above the sea to the grade its rivers would build, which
  Earth's open lowland basins are filled to (the West Siberian, the Amazon). A fill to that grade
  would have to be blended out over the margin, or the coast would follow the craton profile's
  contour. 2026-10-10, H1.
- **Two misses H1's ground exposed, recorded rather than fixed (H1).** `GeographyAuditTest`'s
  pooled tropical band: desert covers 0.71 of the world's own share between 0 and 15 degrees
  against Earth's 0.27 and its bar of twice that, seed 42 reading 1.25; the horse latitudes' clause
  holds. The climate is not this chunk's, and the cause is not isolated. And `LakeBodyTest`: seed
  42 at 512 rows holds a three-cell lake (lake 15) whose surface stands at the ground of the one
  cell between its two hollows, to the sixth place, and the river stage leaves that cell dry, so
  the lake is two pieces at one level; the pocket rule's tie at the saddle is the river stage's
  (`LakePockets`). 2026-10-10, H1.
- **The platform's basin fill has no device path (H1).** `PlateStage.fillContinentalBasins` is a
  priority flood over the whole grid, run once per world on the processor, like every depression
  fill in the pipeline (`FlowRouting.fillDepressions` has none either). A priority flood is
  sequential by construction; a device path would be a parallel fill (an iterative minimum-spill
  relaxation, held to the processor's answer), and its cost on the processor was not measured
  apart from the plate stage. 2026-10-10, H1.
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
- **The hotspot trails' plate turns are drawn from one measured turn (K2).** A plate turns at each
  of the planet's reorganizations by an angle drawn uniformly up to the Hawaiian-Emperor bend's 60
  degrees either way (`PlateStage.plateTurnRadians`): Earth gives the Pacific's turn well
  measured and no distribution of them. The plates' present drift alone builds the belts, so the
  turns live in the trails and nowhere else; a plate history that turns its plates at the same
  reorganizations would carry them into the belts, the sutures and the old crust (the tectonic
  history entry). 2026-10-08, K2.
- **Land rain moves with the planet's size, wetter on a small one (K1).** With the conversion on
  the ground, seeds 42, 969495 and 7 at 256 rows rain 1.51 times as much on the land of a 6,000 km
  planet as on the 12,000 km one, and 0.94 times on a 24,000 km one (99.5th percentiles 1.32 and
  0.94). `PlanetWidthRainTest` holds the change within the seeds' own spread, 1.63. K2's figures
  for the Earth-sized default are in the entry below. 2026-10-05, K1.
- **The Earth-sized planet's land is dry, and a figure read per cell of the map reads it drier
  (K2).** Mean land rain at 1,024 rows is 445, 353 and 505 mm on seeds 42, 969495 and 7, weighted
  by area on the sphere, against Earth's 715; read per cell of the map, as the Earth-size audit and
  K2's first figures read it, 303, 260 and 361, because a cell at 75 degrees stands for a quarter
  of the ground a cell at the equator does and the polar land rains 63 to 69 mm. The rest of the
  shortfall is three things, none of them a law K2 moved, and none tuned:
  - **The interior.** Land more than 1,000 km from the sea rains 17 to 221 mm (per cell) and is 30%
    of the land's cells on the Earth-sized planet, against 6% for the same seed on the 12,000 km
    planet with fourteen plates, which rains 552 mm on the sphere. The march's only moisture source
    is the sea (GEOGRAPHY.md, "The interior is drier than Earth's"), and a planet with Earth's
    continents has Earth's interiors.
  - **The equator.** Land within 10 degrees of it rains 808, 977 and 1,120 mm, where Earth's
    equatorial land, the Amazon, the Congo and the islands between Asia and Australia, takes
    1,500 to 2,500.
  - **The sea.** The ocean takes 4,110 to 4,190 mm a year on the sphere against Earth's about 1,100,
    eight to twelve times the land's figure where Earth's is one and a half: the march rains most of
    its water out before it reaches a coast. Whether the millimeter conversion, which was set on the
    land, means anything over the sea is the first question.
  Plate count is not the cause: seed 42 with 14, 15 and 30 plates rains 483, 445 and 508 mm on the
  sphere, the continents' draw moving rather than a trend. The same per-cell reading puts the land
  at 38% of the map's cells and 34 to 37% of the sphere (Earth 29%, the sea-level setting being a
  share of cells), and the ice-sheet biome at 3.9 to 4.1% of the land's cells and 1.8 to 2.5% of its
  area (Earth 10.1%). The guards that hold a figure to Earth's read it per cell; reading them on the
  sphere is a change of its own. 2026-10-08, K2.
- **The coast pen is a share of the sheet (K1).** `MapRasterizer.COAST_SHARE_OF_MAP_WIDTH` is one
  pixel of the 2,048-pixel sheet it was matched on, where the river pen is now a width on the
  ground (`RiverPen.FULL_STROKE_KM`); on a planet three times as wide the coast is drawn three
  times as heavy against its rivers. `GroundFiguresTest` lets it stand by name until this is
  decided. 2026-10-05, K1.
- **`RiverConfig.shortestDrawnCourseKm`'s print scale is the 12,000 km world's (K1).** Its KDoc
  reasons from a whole world printed at about one to forty million, which is a sheet 30 cm wide for
  the 12,000 km world and a meter for Earth's; the 100 km it sets is a length on the ground, so on a
  larger planet the shortest drawn course is a smaller part of the sheet. Whether it should follow
  the sheet or the ground is the same question as the pens'. 2026-10-05, K1.
- **The relay crest's KDoc gives its wavelength as 100 km; the constant is 200 (K1).**
  `PlateStage.RELAY_CREST_WAVELENGTH_KM` is 200.0, the lattice's cell on the ground, and the KDoc
  above it says "its longest wavelength, 100 km, and its octaves, two, down to 50 km". One of the
  two is a misreading of a Perlin lattice's cell as its wavelength; K1 kept the 200 km lattice
  bit for bit. 2026-10-05, K1.
- **Two-height erosion is shelved on `chunk/e1-erosion-scale` (E1, 2026-10-04).** The branch splits
  each cell into a channel bed and a mean ground, with an in-cell closure for the relief between
  them, implicit lake outlets that carry each basin's actual surplus, rivers routed on the bed, and
  a drawn dissection from the stored in-cell relief. It brought the same world's denudation across
  grids from about x3.1 to x1.2-1.3, gave about half again as many lakes, closed dry basins and
  spilled wet ones, and removed seed 42's ruled bar of standing water at 512 rows. It was not merged
  because the picture at 1,024 rows was worse than main's: the drawn dissection read as evenly
  crumpled ground and flattened ridges, escarpment rims and range fronts; seed 7's north-western
  island grew a straight coast about 130 cells long and a rectangular dry tint; and a whole world
  took about 85 s against 50 s. With one grid the cross-grid motive mostly lapsed. Revisit with the
  planet-size input, when cell width will vary again: start from the branch's ledger rows (E1a, E1a
  round 2, E1b+c), and make the drawing carry ridges and valleys at the relief's own scale before
  anything else.
- **The desktop's Copy link opens a different world (G1).** File ▸ Copy link to this world writes
  an address for `cartogenesis.com/app/`, which is now the frozen browser preview: it makes the
  linked seed and settings with the generator as it stood at 8198db27, so the world it opens is not
  the one the link was copied from, and the size in the link is honored up to the preview's 1,024.
  The site's seed reel and its band caption link there too, beside pictures the current engine
  drew; the page now says the preview's generator is older. Decide whether the desktop should stop
  offering the command, say what the link opens, or point it somewhere that makes today's world.
- **The browser-only wording the interface still carries (G1).** G1 removed the browser module
  and the Wasm targets and kept, on purpose, what a revival would restore onto
  (docs/WEB_VERSION.md): the `Platform` members a browser implements (`openedAt`, `worldLinkBase`,
  `BROWSER_TAB`), the `expect` declarations, the suspending accelerator seams, and the data export's
  one-zip path. Those stay. What could go is wording: the compact arrangement's phone sentences,
  `FakePlatform`'s browser defaults (512 rows) where a test does not need them, and KDoc that speaks
  of the browser as a current front end.
- **The audit tier still makes worlds at 2,048 and 4,096 rows (G1).** The application makes one
  grid, 1,024 rows, and opens saves of other grids; the audit classes that export, save and draw
  at 2,048 and 4,096 (`ExportAuditTest`, `SaveResolutionAuditTest`, `GpuExportBenchmarkTest`, the
  render galleries, `renderSiteImagery`'s figures at 2,048) were written for the ladder. Which of
  them still earn their minutes is a decision for the budget; the site's figures at 2,048 rows are
  a picture of a grid the application no longer makes.
- **`:desktop`'s comments on heap and export sizes (G1).** `desktop/build.gradle.kts` says exports
  at 4,096 and beyond are the point of the module, and the packaged application's
  `MaxRAMPercentage` comment reasons from 4,096 and 8,192 exports; neither is offered now.
- **A deep-tier entry names a method that does not exist.** `worldgen/build.gradle.kts` lists
  `RiftSegmentationTest.the unsegmented rift fails every one of those` under `plates`, and the class
  has one test, `a flooded rift's gulfs, bridges and width are reported, segmented and plain`, which
  therefore runs in the everyday tier. Found during G1.
- **`--gpu-check` probes the erosion sweeps and the export raster only.** The ocean's and the ice
  sheet's shaders compile on the same context and are not reported; a driver that takes one and
  refuses another would be seen only as a world drawn on the processor.

- **The implicit incision has no graphics-card path (Fix 3b's stage 2).** Fix 3b replaced the
  explicit cut with Braun and Willett's implicit update on the processor (`HydraulicErosion.incise`):
  one walk of `FlowRouting.drainageOrder` backwards, receivers first, each cell
  `z' = (z + F z_r') / (1 + F)`, with a cell at or below its base level left alone. The incision has
  never had a device kernel (the explicit one did not either), so this adds the first, not a parity.
  The specification, for the next session:
  - **The per-cell map.** Each cell's new height is a function of its receiver's new height `x`:
    `z' = min(c, a + b x)` with `b = F / (1 + F)`, which is at least 0, `a = z / (1 + F)` and
    `c = z`, the cap of not cutting a cell at or below its receiver (at or below its base, `a + b x`
    is at least `z` and the minimum keeps `z`; above it, `a + b x` is under `z`). `F` is computed
    per cell as the processor does, `Rates.courantCoefficient * sqrt(share) * erodibility / step`.
  - **Composition.** Maps of that form compose into the same form: a cell's map applied after its
    receiver's, `min(c1, a1 + b1 min(c2, a2 + b2 x))`, is `min(C, A + B x)` with
    `C = min(c1, a1 + b1 c2)`, `A = a1 + b1 a2` and `B = b1 b2`, because `b1 >= 0` lets the outer
    affine map pass inside the minimum. So pointer jumping works on `(a, b, c)` triples: each pass
    replaces a cell's triple with its composition with its receiver's current triple and its
    pointer with its receiver's pointer, and after `ceil(log2(depth))` passes every cell's triple is
    expressed against a terminal.
  - **Terminals.** A cell whose receiver is sea is a terminal at the round's shoreline height; a
    cell whose receiver stands under a filled basin's water by more than the pond depth is a
    terminal at that water's surface (the processor's `baseLevel`); a cell with no receiver (the
    polar edge) keeps its height, the triple `(z, 0, z)`. At the end each cell's height is its
    triple evaluated at its terminal's level.
  - **Buffers.** Separate read and write buffers for the triples and the pointers in every pass,
    never updated in place, so a pass reads only the previous pass's values and the result does not
    depend on the order the device runs the cells in.
  - **Dispatch count.** From the measured chain depth: the longest receiver chain on the round's
    network, taken on the processor from the drainage order (or bounded by a first pass), and
    `ceil(log2)` of it passes; it is a few thousand cells at 2048, so about twelve passes.
  - **Parity.** Against the processor, cell for cell, as `GpuErosionTest` does for the thermal
    sweeps. Sums of `a` terms along a chain of thousands accumulate float error; the processor
    carries the update in double and rounds once per cell, so the device's tolerance has to be
    derived from the chain depth, not assumed. The deposition walk stays on the processor, fed the
    cuts the device returns.
  2026-09-25, Fix 3b.

- **The erosion's calibrations set under the capped explicit cut are open (Fix 3b).** Re-examined
  when the implicit update let the law set every cut, and none re-tuned:
  - `ErosionConfig.transportCapacity` (20) is a ratio to the incision's coefficient and a
    measurement that it barely matters, neither of which read the cap, so it stands; it is not an
    Earth figure. The deposition keeps under a hundredth of what the rounds cut (0.8 to 0.9% on
    seeds 7, 42 and 1234 at 512).
  - `ErosionConfig.deltaShare` (0.15), `deltaFreeboardMetres` and `deltaMinCatchment` were chosen
    by what they did to the culture guard's figures on the capped worlds: set to make worlds pass.
    An Earth figure for the share of a river's load its delta keeps would derive the first.
  - `ErosionConfig.outletIncisionRatio` (1.125) was chosen on the largest lake at three grids,
    also to make worlds pass. On the law's terrain the notch left seed 99 a lake 2.1 times the
    Caspian's share and the fill 82% as deep as the control's; once a lake falls with its outlet
    seed 99's lake is under the Caspian's share, seeds 718106 and 7 keep more than half their
    water, and the fill stands 82.5% as deep (`OutletIncisionTest` records both).
    Whether a knickpoint should cut harder than an ordinary reach at all is the question.
  2026-09-25, Fix 3b.

- **The channel network the implicit incision leaves grows denser on a finer grid, and the round's
  length is not why.** `ScaleFreeTest`'s channel-head clause reads 1.38 to 1.48 from 512 to 1024 on
  the four standard seeds (1.42 to 1.54 once a lake falls with its outlet), over its 1.35, where the
  capped update read 1.15 to 1.23. Measured at Fix 3b's review round: at 1024 with twenty-four rounds
  of half the years, the density is 1.004, 1.019, 1.000 and 0.999 times the stock 1024's on seeds 7,
  42, 1234 and 99. The time step has converged; the growth is the grid's, and the round's length is
  not a resolution parameter for it. Not isolated: whether it is the criterion reading a slope over
  a shorter step, `F` doubling at a fixed catchment when the cell halves, or the routing. A 2048
  comparison would say whether it settles. 2026-09-25, Fix 3b and its review round.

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

- **Steep flanks are combed by single-cell gullies down the columns, and the implicit incision makes
  it show (rule 13).** On the renders of seeds 7 and 42 at 1024 the flanks of east-west ranges carry
  straight north-south gullies about a cell apart. Measured on steep land (a fall over 20 m/km to the
  receiver) at 1024: 59 to 64% of cells drain straight down a column on all three trees measured
  (main, the capped update and the implicit one), where the router's own rule on ground with no
  preferred bearing sends 44.9% down a column (35% was the nearest bearing's figure, the wrong rule;
  see the restatement below); and 21 to 29% of those have both row neighbours draining the same way
  on all three. So the column preference is not new. What is
  new is that the law now cuts those channels to grade, twice as much ground is steep (155,444 cells
  against main's 71,442 on seed 7), and the comb that the cap kept shallow is plain to the eye. The
  geometry guard does not see it. Earth's first-order valleys are spaced by the ratio of hillslope
  transport to incision (Perron, Kirchner and Dietrich 2009), and this model's hillslopes have no
  length of their own (the X1d entry above); a transport length in kilometres, and a guard on the
  share of steep ground draining down a column against what the cell's shape predicts, are what
  would answer it. 2026-09-25, Fix 3b.

  **The update does not make the comb (Fix 3b's review round, reported).** On synthetic ridges on a
  256 grid (cells 46.9 km by 23.4 km), a 4,000 m crest falling linearly over 50 cell widths either
  side with 2 m of roughness, twelve rounds at 0.29 and 0.738 mm a year, the channels (eight cells
  upstream or more) follow the fall line on both bearings under both updates: 94 to 99% down a
  column on the east-west ridge and 89 to 92% along a row on the north-south one. The share of
  channel cells with a parallel channel draining the same way within two cell widths of ground
  across the fall line is 97 to 99% under the capped update on both bearings and 56 to 59%
  (east-west) and 69 to 71% (north-south) under the implicit one. The cap combs more, and more
  evenly; the implicit update combs less, and no more on east-west ridges than north-south, and
  cuts what comb there is to grade. With 20 m of roughness on a 1,500 m crest, where the roughness
  outweighs the ridge's fall, the order is the same (61 and 80% capped, 19 and 51% implicit). The
  columns the generated worlds' steep ground prefers are therefore not the update's; what they are
  is not isolated. The steep-cell count used above is no instrument for it once the valleys are cut
  deep: on the synthetic ridges the steepest third of the ground is valley walls, and it drains
  across the fall line (62 to 68% along a row on the east-west ridge).

  **What the routing gives on planes, and what is left (Fix 3b's comb round, restated).** The
  review round's cause paragraph read the steep ground's column share against 35%, the share the
  nearest of the eight bearings would give on cells half as tall as wide. The router is not that
  rule: it is Tarboton's facet direction with Fairfield and Leymarie's Rho8 draw, which takes the
  diagonal with the share of the facet's far edge the descent crosses, so its mean step is true but
  it takes the cardinal more often than the nearest bearing does. Its own expectation over isotropic
  bearings is 44.87% down a column, 15.31% along a row and 39.82% on a diagonal; on production's
  router, on planes at 360 bearings on three seeds, it takes 45.04, 15.38 and 39.58%, each within
  1.5 standard errors (`RoutingGroundTest`, which fails the plain steepest-of-eight rule at 35.6,
  14.4 and 50.0). Against that baseline the review round's figures read: the isotropic synthetic
  surfaces 47.4 and 51.4% down a column, 2.5 to 6.5 points over the rule, which is the ensemble of
  rough, filled, steep-selected ground and not a plane; the terrain before erosion 41.8 and 44.5%,
  at the rule; and the finished world 59.1 and 60.5%, 14 to 16 points over it. So the router is
  not the cause on planes and has no residual worth correcting there; what the rounds do is.
  Whether that is a feedback, a channel cut down a column tilting its neighbours down the column,
  is what the comb round tests next.

  **Three rounds of experiments, and the planned fix: square cells.** `CombGuardTest` measures the
  comb and records it as a known failure (0.41 and 0.52 km of comb per 1,000 km² down a column on
  seeds 7 and 42 at 512, against 0.06 and 0.08 along a row). The rounds established three things;
  the figures are in docs/DESIGN_LEDGER.md, Fix 3b.
  - **A feedback.** On the same steep cells followed through the rounds, the column share goes
    from the router's own figure to about 57%: the rounds turn two diagonal steps in five, and half
    the row steps, into column steps.
  - **Out of reach of any draw.** 85 to 87% of the combed cells have a descent clamped to their
    cardinal, which every draw leaves where it is: a Rho8 draw in clamped descent left the comb as
    it was.
  - **Sub-grid transport costs the valleys.** Diffusion at the law's own scale cuts the comb by three
    quarters to four fifths, but takes a third of the valleys' depth and a fifth to a third of the
    network, and still leaves ten times the guard's floor.

  The fix is cells square on the ground, twice as many across as down, so a column and a row are
  the same step. `CombGuardTest` is its acceptance test. 2026-09-26, Fix 3b.

  **What square cells did (Q2).** The one-sided comb is gone: at 512 rows the larger axis carries
  1.10 and 1.09 times the smaller's comb on seeds 7 and 42, where the 512 by 512 grid's columns
  carry 6.8 and 6.6 times its rows', and `CombGuardTest` holds it two-sided. What is left runs as a
  known failure of its own: 0.16 and 0.15 km of comb per 1,000 km² on seed 7's two axes and 0.20
  and 0.18 on seed 42's, seven to ten times the 0.021 the router makes on isotropic ground over the
  same land. It is made in the hydraulic rounds (the same network on the ground the rounds were
  handed combs 0.000 to 0.001), and over the rounds the steep cells' steps turn from the diagonal to
  both axes alike (41.7 and 42.0% diagonal before, 32.2 and 33.0% after); whether that turn is the
  cause is not isolated, and the figure is the census's as much as the ground's, 1.6 to 1.8 times as
  large with a sustained reach of 5 cells as with the 6 that 60 km takes. The bearing census
  (`BearingCensus`) reads the channels at the two axes 2.2 to 2.6 times as often as the fall line
  and at the diagonal 1.4 to 1.6 times. A transport length in kilometers, above, is still the
  candidate. 2026-09-28, Q2.

- **The sea-level percentile hands the sea's highest cell to the land where the sea fills its rank
  exactly.** `SeaLevelStage.thresholdAtRank` finds the bin where the cells counted so far reach the
  target rank, `>=`, and when the target is the bin's last cell the index is clamped to it and the
  returned threshold is the highest *sea* value, so every cell at that value counts as land: cut at
  half sea, four cells at 0.1, 0.1, 0.9 and 0.9 come out all land, and four at 0.1, 0.2, 0.8 and
  0.9 three land of four. On a real world the error is a cell or a few; on a synthetic one whose
  sea shares a depth it is the whole sea (Fix 3's clock
  guard gives its sea distinct depths and reads the catchment as the stage defines it). The smallest
  fix is `>` in the bracket search, which finds the bin holding the target rank's own cell and
  returns its value. Every world moves by the cells at the boundary, so it wants a fingerprint check
  of its own. 2026-09-25, Fix 3.

- **The flat potential's cost sits on rule 8's line.** After Fix 3 seed 7's flats at 512 held 2,696
  raised cells in 478 flats and a pass cost 3.4 ms, 1.00% of a generation over 33 passes. On the
  law's terrain (Fix 3b) they held 3,147 cells in 476 flats at 5.8 ms a pass, 2.02% of a 9.4 s
  generation. Since 4a solves the ocean on the processor, the generation is longer: 479 flats and
  3,223 raised cells at 3.4 to 3.7 ms a pass read 0.99% of a 12.2 s generation in one run and
  1.03% of an 11.0 s one in the next. A line the share straddles with the machine's load cannot be
  asserted, so `FlatCourseTest` now prints it (`F30B COST`) rather than recording a known failure
  that flips. Whether the potential needs a device path is still open. A device path, or a solve
  whose cost does not ride on the flats' size, settles it either way, and a faster ocean would put
  the share back over the line. 2026-09-25, Fix 3 and Fix 3b; 2026-09-27, 4a.

- **The Earth reference behind the river density is one dataset.** The Cartography panel's River
  density slider scales the ink from a quarter of Earth's figure to every course the sheet's scale
  allows, with Earth's figure as the default mark, so the reader can now have the old drawing back
  or a barer one; what stands is the figure the default is measured against. **It is one atlas.**
  Natural Earth's linework is hand-smoothed and hand-ranked and its own
  documentation recommends the 1:10M tier around 1:30M with supplements elsewhere, so 0.001707
  km/km2 at 1:50M is a chosen benchmark and not a constant of cartography; a named printed atlas
  sheet counted at 1:25M to 1:35M would be the independent check the brief asked for and was not
  found. **The count exponent is two points.** 0.751 between the 1:10M and 1:50M tiers, used for
  the crowding lattice's pitch and nothing else, with no published law behind it; the 1:110M tier
  is thirteen rivers and is a token selection rather than a third point, though it does set the
  slider's bottom mark (it draws a quarter of what the law asks of its scale). **The two rulers
  differ.** The reference is measured on the sphere over Earth's real land area and this map is
  measured in the generator's planar equirectangular kilometres over a rectangular cell area, so the
  agreement is a calibration in this map's own units and not a claim that the two draw the same
  physical length of river. 2026-09-22, X1c.

- **The river crowding lattice is a square grid, and CONVENTIONS rule 13 has not measured it.** The
  selection's first pass takes one candidate per square of a lattice laid out in ground kilometres
  (`RiverSelection.crowdingPitchKilometres`). It draws no shape - it decides which traced courses
  are inked, and every course keeps its own traced line - but it is a fixed-block operator of the
  kind rule 13 names, and it could in principle space the drawn mouths at the lattice's pitch along
  the rows and columns. Nothing has looked. What would settle it: add the drawn river mouths to the
  geometry guard (spacing by bearing, the nearest-neighbour distances of drawn mouths against the
  same count drawn from the traced set at random), and if the lattice shows, replace it with an
  isotropic spacing rule such as a minimum ground distance between drawn mouths. 2026-09-23, X1c.

- **No setting of the drawing is saved with a world.** The river density slider was asked for
  "saved with the world's render options as the other cartography settings are", and there are no
  such options: `WorldDocument` holds the config, the edits, the labels and the terrain, and every
  Cartography mark - style, view, relief shading, lamp, coastline, graticule - starts at its default
  in every new window. The slider's mark is kept in the application's preferences instead
  (`AppSettings.riverInkStep`), so it outlives the window and applies to every world opened after,
  which is a reader's standing preference rather than one world's. If the author wants the drawing
  saved per world, it is `RenderOptions` made `@Serializable`, a section in the save, a
  `WorldCodec.FORMAT_VERSION` bump and the gzip fixture regenerated (CONVENTIONS rule 11), and a
  decision about which wins when a world's own mark and the reader's preference disagree.
  2026-09-22, X1c.

- **The top of the river density scale is the coastal comb again, by construction.** The top mark
  was asked to reproduce the old rule's drawing exactly, and the old rule drew the comb; so the
  crowding lattice, which runs at every mark, decides only the order there and the fullest square
  is the radical law's own (the figures are in the X1c row). Below the top the lattice still takes
  one eligible, affordable candidate per square before the extra ink goes anywhere (closure can put
  a candidate's trunks in squares already taken), but its lead shrinks as the mark rises: on
  the four standard seeds the fullest square is 2 against 7-12 without it at Earth's mark and 18-25
  against 19-26 at four times, before the top's 49-70. If the author wants a top mark that draws every river
  and still thins a straight front, it has to stop being the old rule: a cap per lattice square
  that the top keeps would do it, at the price of the exact reproduction. 2026-09-22, X1c.

- **The crowding measure is printed against a control and not against Earth, because a coastline's
  length is fractal.** X1c's lattice is shown to work by the same selection with the lattice
  switched off - the fullest square holds fewer drawn courses with it on, on every standard seed -
  and that is a control, not a bar. The Earth figure the brief asked for, courses per unit of
  coast, is measurable on the same dataset: Natural Earth draws 0.60 river courses per 1000 km of
  its own 595,193 km of 1:50M coastline, and 1.31 per 1000 km of the 918,344 km it draws at 1:10M,
  a mean spacing of 1,658 km and 764 km respectively, which is itself a Töpfer-like 0.48 power of
  the scale. It is not used as a bar because a coastline's length is a property of the scale it was
  traced at: this map's coast is traced off the cell mask and simplified by Douglas-Peucker at half
  a drawn pixel, which is not the generalisation Natural Earth's coastline had, so the two
  denominators are not the same quantity. What would earn it: measure both coastlines at one
  representative fraction under one simplification, then the ratio is a bar. 2026-09-22, X1c.

- **The ink budget is spent in traced centreline kilometres, not in the kilometres the reader
  sees.** `RiverSelection.courseKilometres` sums the traced polyline including the step into the
  water, which is the same quantity the Earth reference measures, while the rasterizer cuts the
  last stroke back by half the mouth step plus half a pen width (`MapRasterizer.trimmedAtTheShore`)
  and skips any segment lying inside open water. The difference is a few parts in a thousand on
  these worlds and it depends on the resolution, the course count and the pen, so the density is
  reported in a unit slightly above the ink. Closing it means measuring the overlay's own segment
  lengths, which the selection cannot do because it runs before the overlay is laid out; the
  honest cure is to measure both in a guard and record the gap. 2026-09-22, X1c.

- **On a smooth steep coastal slope the valleys' spacing falls as the grid refines, and faster
  than a spacing fixed in cells would.** X1d measured the author's comb on 969495's eastern peninsula on one line fixed in
  kilometres (`RangeFront.measureLine`, printed by `CoastalSpacingAuditTest` as AUTHORS COAST), a
  367 km coast where a plateau at 1,100 to 1,900 m falls to the sea over 100 to 150 km: catchments
  of at least 1,440 km2 reach it 62.3 km apart at 512 and at 1024 and 24.2 km apart at 2048, over
  2, 5 and 11 gaps, and the traced courses 124.5, 62.3 and 19.4 km over 1, 5 and 12. From 1024 to
  2048 that is 0.39 and 0.31 of the coarser figure, where a spacing fixed in cells keeps 0.50 and
  one fixed on the ground 1.00; matched coasts elsewhere keep 0.89 (catchments, interquartile 0.69
  to 1.28) and 0.86 (traced). The hypothesis, not established: the hillslope process is the thermal
  pass at `ErosionConfig.criticalFallMetresPerKm`, a slope threshold with no length of its own,
  where Earth's first-order valley spacing is set by the ratio of hillslope transport to incision
  (Perron, Kirchner and Dietrich 2009, Nature 460), so on ground smooth enough that nothing else
  converges the flow the cell may be the only length left. The fix chunk would first test that on
  this line (a synthetic ramp at two grids, or a 4096 world if the heap allows) and widen the
  sample to the other smooth coastal ramps, since five gaps at 1024 is a weak discriminator; then
  give the hillslopes a transport length in kilometres, with GPU parity under the erosion seam. Its
  guard is the measured figure: the line's catchment spacing at 2048 over 1024, 0.39 today, inside
  the matched coasts' interquartile range between those grids, 0.69 to 1.28, shown failing on
  today's world first. 2026-09-22, X1d.
- **What spaces the valleys that reach the divide is not known, and the instrument's own floor
  sets the figure X1d reads.** Under X1d's instrument they are about 70 km apart on straight coasts
  and mountain fronts at every grid (66 to 71 km pooled), steady in kilometres front by front across
  512, 1024 and 2048; but halving the catchment floor takes that to 47 to 52 km and doubling it to
  76 to 101 (the divide's strip width barely moves it), so the value is the floor's and the
  steadiness across grids is what a floor in square kilometres would impose anyway. Halving and
  doubling `TerrainConfig.reliefCornerKm` and the belts' half-widths, and changing
  `TerrainConfig.octaves` by one (doubling and halving the finest wavelength), drew no consistent
  proportional response (0.82 to 1.18 of stock at 2048). The spacing barely follows the divide
  proxy's half-width (log-log slope 0.21 to 0.32 on coasts). What would settle it is a measure with
  no area floor: the spacing spectrum of valley axes along a coast (the dominant wavelength of the
  elevation profile a fixed distance inland), taken at three grids. Untested: the crust margin's
  300 km band (then `TectonicsConfig.crustMarginKm`, since TH1-1 the history's rifted margin,
  `riftedMarginWidthKm`), the erosion's own lengths (`debrisTravelKm`,
  `deltaReachKm`, `outletReachKm`), and the instrument's reference grid and shortest front, which
  were not varied. 2026-09-22, X1d.
- ~~**The land's outlines are consistent with cell-space anisotropy in the kilometre metric.**~~
  Answered by Fix 2, 2026-09-24. The terrain noise's lattice and `PlateStage`'s boundary distance
  were put on the ground with every other operator Audit III found counting a row as a column, so
  which of them carried the twofold figure was not separated. On the four standard worlds at 512 the
  coastline now projects 1.32, 1.41, 1.41 and 1.41 times as far east-west as north-south, 1.39
  pooled, where the same measure read 1.88 to 2.00 before (`GroundIsotropyTest`). What is left is
  the incision's cap per step, Audit III's B-D1, which cuts a channel running north-south half as
  far a round; the test records it as a known failure. Fix 3 put the erosion in one unit and the
  ratio came to 1.12 pooled, still over on seed 1234 at 1.19. Fix 3b's implicit update took the cap
  away and the notches are the same depth by bearing, and the ratio still reads 1.12 pooled, seed 99
  past what its length allows at 1.16; `GroundIsotropyTest` records it under a finding of its own,
  the cause not isolated.
  Over the seven worlds `CoastalSpacingAuditTest` prints, the coastline reads 1.41, 1.48 and 1.53 at
  512, 1024 and 2048 where it read 1.93, 1.99 and 2.06, and the 2,000 m contour 1.46, 1.47 and 1.48
  where it read 1.99, 2.00 and 2.04. The coast's figure still rises with the grid; why is not
  measured.
- ~~**The map draws a world twice as wide as it is tall on a square sheet, so land that is round
  on the ground reads twice as tall as it is wide.**~~ Answered by Fix A, 2026-09-24: every picture,
  on screen and exported, is drawn on the true-shape sheet (`SheetGeometry`), a cell two pixels
  wide and one tall with its colour copied exactly and the ink laid over it at its own width; the
  cartouche quotes the sheet's one scale. The other half of the answer, grids twice as many cells
  across as down so a cell is square on the ground, is still open and reuses the same geometry.
- ~~**On the true-shape sheet a cell is two pixels wide, so what the raster decides a cell at a time
  is two pixels wide where it runs north-south and one tall where it runs east-west.**~~ Answered on
  square cells, 2026-09-28, Q4: a grid twice as many cells across as down is drawn a cell to a pixel,
  and `RasterMarkWidthTest` holds the raster's coast, read off the drawn sheet, to the same thinnest
  and commonest run either way. On the gallery's world at 512 rows both are one pixel (mean 1.32
  along the rows, 1.34 down the columns); the same seed on the 512 by 512 grid, the clause's control,
  reads two pixels along the rows and one down the columns. Since Q5 the applications name every
  size by its rows and ask for grids twice as many cells across, and `PanelKnobsTest` holds every
  size on the ladder and on the export row, through the chips, an export, the settings and a link,
  to a cell a pixel (on the ladder as many cells tall as wide it fails: 512 drew two pixels a cell
  across); the two-pixel branch of the sheet stays for such grids and is held by
  `SheetExpansionTest`'s and `GpuRasterTest`'s cases on them. 2026-09-24, Fix A.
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
- **The ocean's device path is slower than the processor.** Chunk 4a's circulation and heat are
  solved on the card behind `OceanAccelerator` and agree with the processor to the bit, but each
  batch of relaxation passes goes to the card and comes back, and the multigrid's restriction,
  prolongation and Krylov steps stay on the processor between batches: the whole stage takes 5.0
  to 6.7 s with the device against 1.7 to 2.8 s without it on seeds 42, 718106 and 59758
  (`GpuOceanTest`). Keeping the whole V-cycle resident on the card, the transfers and the Krylov
  vectors with it, is what would make the device pay; until then the graphics switch costs the
  ocean time. 2026-09-26, 4a.
- **The gyres' boundaries run along lines of latitude.** The belts' stress is a function of
  latitude alone, so where the regional wind is weak the curl changes sign along a row and the
  boundary between a subtropical and a subpolar gyre, and the warm band beside it, runs straight
  across a basin: on 969495 at 2048 at about 41 to 45 S and 43 N, softened by the eddies to a
  gradient about 100 km wide but straight. Earth's are bent by the pressure cells over the oceans
  and by the separated boundary currents' paths (the Gulf Stream's and the Kuroshio's extensions),
  which Stommel's balance with no inertia does not make. Chunk 4b-1 tried the cells and found them
  out of this model's reach: a thermally forced linear layer gave an annual pressure near zero and,
  under surface drag, a smooth response of 3 to 8 hPa per half-year that left the curl's zero line
  straighter than the regional wind already on main does. Measured as the zero line's range of
  latitude over a basin's interior, in kilometers, over the basin's width: 0.006 to 0.045 on the
  four standard seeds' northern basins at 512 with main's wind, and 0.000 to 0.006 with the solved
  pressure over belts left unmigrated; with the belts migrated by the seasons it read up to 0.086,
  from the extra zero lines the migration put in the curl, not from any bending
  (docs/DESIGN_LEDGER.md, 4b-1).
  **Owned by "Build the atmosphere, so the subtropical highs are real"** below; 4b-1 leaves the
  ocean on main's regional wind. The measure wants Earth's figure from a scatterometer stress
  climatology (Risien and Chelton 2008) before it becomes a bar; Gray et al. (2020, *Geophys. Res.
  Lett.*) describe the North Pacific's line as nearly zonal near 40 N, so the bar will be small.
  2026-09-26, 4a; 2026-09-28, 4b-1.
- **Build the atmosphere, so the subtropical highs are real.** An action item, owned by a chunk of
  its own. **What it is:** a stationary-wave model of the troposphere with at least two layers, or
  explicit vertical modes, forced by the latent heating of the model's own rainfall (the monsoon's
  Rossby response that puts a subtropical high west of a heated continent: Rodwell and Hoskins 2001,
  *J. Climate* 14, 3192-3211), by the land-sea contrast and by the Hadley cell's descent; with
  multi-day damping for the free atmosphere and the boundary layer's drag kept separate; every
  scale derived from the planet's radius and spin (`WorldScale`); and a graphics-card path behind
  the accelerator seam. **What it unlocks:** pressure cells over the oceans, so the gyres' fronts
  bend (the entry above); the wind 4b-2's march reads; and the rain and the deserts that follow a
  real circulation. **Where to start:** the solved, linear, damped single-layer response 4b-1 built
  and then took off the branch, `PressureResponse` in commit b50119c on `chunk/4b1-sea-wind`
  (`PressureResponseTest` beside it). It solves `αΦ - ∇·(c²a∇Φ) + c²(∂b/∂y ∂Φ/∂x - ∂b/∂x ∂Φ/∂y)
  = αΦ_eq` with land's and sea's drags, `a = ε/(ε²+f²)`, `b = f/(ε²+f²)`, as an advection-diffusion
  problem on the ocean's multigrid, and it is verified: a forced strip's reaches at 30 degrees read
  1,579 and 859 km against the analytic 1,580 and 851, and a cooled disc's centroid moved 562 km
  west against the analytic drift over α of 566, halving to 284 against 285 at twice the radius,
  at aspects 1.0 and 0.5. **What 4b-1 learned:** a layer forced by the thermal contrast alone has
  an annual mean near zero, because the energy balance gives land and sea nearly the same annual
  temperature, so the linear response to the year is nothing and only the seasons have cells; and a
  surface drag of 3 to 6 hours in the layer's momentum spreads the response over 900 to 2,100 km
  and cuts it to a quarter or a third of its forcing, while damping it at the layer's own rate
  (Gill's ε = α) lets the long Rossby wave carry it 2,700 km west at 30 degrees and 22,600 at 10.
  **The scale warning:** this world's β is 3.3 times Earth's, so its westward drift is 3.3 times
  faster and its equatorial radius √3.3 times shorter, and a response reaches a far larger share of
  a small planet than of Earth. Eastern-basin highs are plausible from such a model but not
  guaranteed; a second reader's view, recorded with the maintainer's decision of 2026-09-28.
- **The regional wind blows 30 to 35 m/s in some equatorial basins.** `PressureWind.surfaceWind`'s
  down-gradient limit divides the pressure gradient by the surface drag alone where `f` vanishes,
  and the pressure it is given carries the highlands' lapse, so near the equator a steep departure
  becomes a gale: the ocean's annual stress along the equator reads 1.3 N/m² in seed 42's basin at
  map columns 0 to 17 and 1.8 in seed 1234's at columns 15 to 27, at 512, where the belts' trades
  give 0.083. Chunk 4b-1's upwelling responds to it: the equatorial rise goes as the stress, 15.4
  m/day on the grid's rows beside the equator under the belts' trades (15.9 analytic) and some 250
  to 345 m/day under those stresses, so those basins' upwelling
  is too strong until the wind is fixed. **Owned by "Build the atmosphere, so the subtropical highs
  are real"** above, whose solved response replaces this wind. 2026-09-28, 4b-1. With the smoothing on the sphere
  (A1-2) the fastest annual regional wind within 30 degrees of the equator on seed 42 at 512 rows
  rose from 17.5 to 24.9 m/s, the mean from 3.0 to 3.3: the Gaussian keeps more of a steep
  departure than the cell-counted box it replaced. 2026-10-09, A1-2.
- **A world with no seasons has its trades' leg reverse on the equator.** `SurfaceBelts.hadleyLegNorth`
  takes the Hadley leg's direction as its year's mean under the ITCZ's migration, `-(2/π) asin(φ/T)`,
  which passes through zero on the equator for any tilt `T` above zero. With seasons off, or a
  tilt of zero, the ITCZ does not migrate, the mean is the instantaneous leg, and it reverses
  between the two rows either side of the equator, where its down-wind Ekman transport converges
  and sinks the water the easterlies raise, as every world's did before the leg was fixed (13 m/day
  down where the easterlies raise 16). Earth's surface meridional wind passes through zero across
  the ITCZ's own width even at an instant: the Hadley cell's surface branch carries no mass at its
  rising edge. Deriving that profile, rather than fitting a width, would close it for every tilt.
  2026-09-28, 4b-1.
- **The fishery reads a cold anomaly over a shelf as upwelling.** `NationStage`'s fishery rule
  (around its line 654) calls any negative anomaly over a shelf an upwelling. Since 4b-1 the ocean
  solves the upwelling itself (`OceanStage.upwellingMps`), and the rule could read the rate of rising
  water rather than its temperature's shadow; left as it is, measured through the coastal
  habitability gap (6.1% pooled, `OceanCurrentTest`). The site's data-view pictures (currents,
  temperature) also still show 4a's ocean and wait for the refresh after the square grid.
  2026-09-28, 4b-1.
- **A planet's size and spin are not yet settings.** Everything the ocean solves reads the radius
  from `WorldScale.radiusMeters` and the spin from `WorldScale.ROTATION_RATE_PER_S`, and
  `OceanPlanetSizeTest` holds the laws at twice the radius, the eddy diffusivity's equatorial
  deformation radius among them (`OceanHeat.diffusivity`); what a setting would still need is
  every other stage's lengths audited the same way, and a spin read from the setting where
  `ROTATION_RATE_PER_S` is read now. 2026-09-26, 4a.
- **Chunk 4a's climate moved the drawn ice's straight runs at 2048, recorded for the ice chunks.**
  The drawn ice follows the climate, so solving the gyres moved `ICE_EDGE_ALONG_A_ROW`'s marks in
  the 2048 census (`GeometryExpectations.at2048`), base 3a66025 against 4a's head: seed 42's
  facets clean against 199.0 cell widths; 969495's clean against two runs, 215.0; 1234's 179.3
  against 188.6; 718106's 273.0 at (1030, 1761) against two runs, 189.0 at (998, 1784); 99's
  row-bearing preference clean against 1.647; and 59758's cleared, 1.555 against clean. They go
  to the ice chunks, which will change what the map draws as ice: the maintainer has chosen that
  the drawn ice follows the sheet's thickness, which retakes every one of these. 2026-09-26, 4a.
- **Peoples' borders follow circular arcs on 59758 at 2048.** Two arcs of about 123 degrees on
  circles 10 to 12 cells across, `PEOPLES_BORDER_ARC`, a finding first made by 4a's census: base
  3a66025 clean, 4a's head two. The peoples settle by habitability, which the solved currents
  moved, so this is 4a's climate reaching a rule of the peoples' that draws a round edge where
  its inputs allow one. 2026-09-26, 4a.
- **A realm border follows a circular arc on 59758 at 2048.** One arc of 127 degrees on a circle
  11 cells across, 0.22 cells rms, `REALM_BORDER_ARC`: base 3a66025 clean, 4a's head 127.5.
  Realms follow habitability too, so this is 4a's climate moving a border onto a round path, as
  with the peoples' arcs above. 2026-09-26, 4a.
- ~~**Six operators still count a row as a column, each outside Fix 2's list.**~~ Closed on every grid the application makes by the switch to square cells, 2026-09-29, Q6: since Q5 every size is a grid twice as many cells across as down, so a row and a column are the same length on the ground and each of the six reaches as far one way as the other. A grid of cells twice as wide as tall, which
  only a test now builds, still has it. What follows is the entry as it stood. Found by reading the
  code, not by a guard: the climate stage's rainfall blur (a square box of cells, sized by
  `RAIN_BLUR_REFERENCE_WIDTH`) and its two coastal-reach blurs, the water exposure and the offshore
  anomaly's spread, whose radius is `OceanConfig.coastalReachKm` read as whole cells (chunk 4b,
  the coastal climate); the realms' two blurs (`NationStage`); the seeded field that jitters flat
  routing and the lake balance, a lattice of `FlowRouting.SMOOTH_FIELD_PERIOD_KM` read as whole
  cells each way (`FlowRouting.smoothSeededField`); the thermal sweeps' count,
  which spends `debrisTravelKm` as sweeps of one cell, a row down a column
  (`ErosionStage.sweepsFor`); and the glaciation's two distance fields (the `JumpFloodDistance`
  entry below). On square cells, the grid the switch of Q1 to Q6 moves the application to, each of
  them reaches as far one way as the other. 2026-09-24, Fix 2; 2026-09-28, Q2.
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
- ~~**The incision and the routing measure a step in cell widths whichever way it runs.**~~ Done by
  Fix 2, 2026-09-24. The routing's facets are built on the ground, a leg of a cell width and a leg of
  a row's height, so a plane falls where it faces: `RoutingGroundTest` routes a dozen planes, the
  ground's diagonal and the grid's among them, each within a quarter of a degree of its bearing, and
  `CoastalSpacingAuditTest` now asserts the 45 degrees it used to assert the 14 against. The
  incision, the transport walk, the notch and the headroom divide a drop by the step's length on
  the ground in cell widths, and the thermal sweeps hold a drop per kind of step on both devices.
  What the ruler does not reach is recorded under `GroundIsotropyTest`'s known failure: the cut is
  capped at half the drop to a cell's receiver in a round, a drop is in proportion to the step, and
  where the cap sets the cut (Audit III's B-D1) a north-south channel is cut half as deep a round.
  Since Fix 3b the cap is gone and the notches read the same by bearing.
- **The moisture march does not conserve its water, in two places.** In `ClimateStage.marchLandStep` the parcel's stock is capped to the cold cap *after* its rain for the cell has been taken, so the water the cap removes over cold ground is neither rained nor carried: it leaves the budget silently. In `marchSeaStep` the rain over open water is reported (`moisture * seaRainPerCell`) but never subtracted from the stock handed to the next cell, so the ocean reservoir approaches saturation whatever the sea rain rate is set to. Both were found by reading the code against the ledger's recycling figure, which therefore does not by itself show the budget is right. The fix is an instrumented budget first (every source, every sink, the storage change and the boundary flux summing to zero per lap), then the two corrections, then re-measuring recycling and the interior mean; it belongs to the chunk on wetter interiors, because closing the sea leak alone will move every coast. Beside it: the 1,000 km depletion length cites van der Ent and Savenije (2011) for a figure that paper gives as 500-2,000 km for tropical and mountain recycling, with 3,000-5,000 km in temperate climates and over 7,000 in deserts, so the constant's justification is misread and the transport time and the rain lifetime want testing separately. 2026-09-21.
  **Measured at C1a.** `MoistureLedger` sums every term of the march per lap, and `MoistureClosureTest` holds the storage change to the sources less the recorded rain; it runs as a known failure. Pooled over the standard seeds at 256 rows the recorded laps leave 15.66 times their sources unaccounted: the open sea's rain never taken out is +15.73 of the sources, the cold cap -0.03 and the row blend (the entry below) -0.05. On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, in millimeters a year over the map's cells: sources 130, 113 and 146 (the sea 63, 58 and 66, the ground 67, 55 and 80), recorded rain 2,250, 2,150 and 2,199, unaccounted +2,120, +2,037 and +2,053, of which the open sea's unremoved rain is +2,143, +2,056 and +2,068, the cold cap -4.6, -6.2 and -6.6 and the row blend -17.8, -12.5 and -8.0. Closing the sea leak alone takes the open sea from 4,186, 4,126 and 4,110 mm on the sphere to 1,384, 1,373 and 1,334 (Earth's ocean takes about 1,030: Trenberth and others 2007), nine tenths of the excess, and takes the land from 445, 353 and 505 mm to 317, 248 and 364, because `ClimateStage.MM_SCALE` was fitted to the leaky march's windward coasts. Raining the cap instead of dropping it adds 10 to 16 mm to the land. 2026-10-08, C1a.
  **Closed at C1b.** The march carries water in kilograms per square meter as fluxes between rows and columns, takes the sea's rain out of the parcel and rains the saturated column's excess where the cold cap dropped it; `MoistureClosureTest` holds every lap to its sources less its rain within a millionth (it reads 2e-14) and the annual field the pipeline reads to its sources less its storage within a hundred thousandth. 2026-10-08, C1b.
- **The march's sideways blend between rows makes and destroys water (C1a).** A slanting wind carries a parcel to a fractional row, and the march samples the column behind it at that row (`ClimateStage.marchRun`): an interpolation, not a flux, so where the slants converge the air that meets is dropped and where they diverge, or a departure is clamped at a belt's edge, it is copied. On the Earth-sized planet at 1,024 rows, by the ledger's per-cell account (`MoistureLedger.Cells.advectionGain`) averaged over five-degree bands, it takes 58, 191 and 94 mm a year net from the cells within 15 degrees of the equator (seeds 969495, 42 and 7), up to 294 in one band where the trades meet, takes 70 to 180 at 45 to 55 degrees, where the westerlies and the polar easterlies meet, and makes 85 to 270 in the bands beside the belt edges at 20 and 40 degrees. The same trades' convergence moved by a conservative donor-cell transport of the same slant piles into one or two rows, because the belts' meridional wind is a step at the thermal equator. 2026-10-08, C1a. **Closed at C1b**: the blend is gone; water crosses rows as donor-cell fluxes and eddy mixing, each taken out of one row and given to the other. 2026-10-08, C1b.
- **The ground gives back water it was never given (C1a).** The return over land (`ClimateStage.marchLandStep`) relaxes the parcel toward saturation over `evapotranspirationLengthKm`, scaled by a wetness read off the previous lap's rain and floored at 0.15 for bare ground, and nothing bounds it by the rain the cell received. On the Earth-sized planet at 1,024 rows the ground's annual return exceeds its annual rain on 42.0, 40.2 and 40.2% of the land's cells (seeds 42, 969495 and 7), while the land as a whole returns 0.65, 0.62 and 0.63 of its rain (Earth's land about 0.6; Trenberth and others 2007, Oki and Kanae 2006). With the return switched off the land beyond 1,000 km of the sea takes 41, 47 and 69 mm against 237, 168 and 285, so the interior is held up by water from nowhere. 2026-10-08, C1a. **Closed at C1b**: the return is Budyko's share of the cell's own year of rain against FAO-56's reference evapotranspiration, the curve the rivers' runoff is the rest of, so no cell returns more than it was given. 2026-10-08, C1b.
- **The climate measures a cell of the equator's width at every latitude (C1a).** The grid's cells are `worldWidthKm / cellsAcross` wide at the equator and `cos(latitude)` of that on the ground. The march charges every step a whole equatorial cell of rain, evaporation and return, and its slant is rows per equatorial cell of zonal travel; `MoistureBudget.convergencePerCell` takes the east-west gradient and the crossing time over the equatorial width; `PressureWind` takes its east-west gradients the same way; and `ClimateStage.waterDistance` measures distance in equatorial cell widths, so polar land reads far from the sea (the land counted 2,000 to 3,000 km from the sea on the Earth-sized planet lies at a mean of 48 to 72 degrees). At 60 degrees a step is twice its ground. Corrected in the march alone, the land's rain moves by 3 to 5% (445 to 465, 353 to 369, 505 to 522 mm on the sphere). 2026-10-08, C1a. **The march closed at C1b**: it charges every step its own ground, `cellWidth cos(latitude)`, and its blur is a Gaussian of one width on the ground. `PressureWind`'s east-west gradients and `ClimateStage.waterDistance` still take the equator's width. 2026-10-08, C1b. **`PressureWind` closed at A1-2**: its gradient is the sphere's (`SphericalOperators`), its smoothing a Gaussian on the sphere; `ClimateStage.waterDistance` still takes the equator's width. 2026-10-09, A1-2.
- **The rain blur carries the sea's rain onto the coast (C1a).** The march's rain is box-blurred over 93.75 km after the march (`ClimateStage.RAIN_BLUR_RADIUS_KM`), sea and land together, and the sea's recorded rain is 4,100 mm. On the Earth-sized planet at 1,024 rows the blur raises the land's mean from 391, 317 and 465 mm to 445, 353 and 505, and the land within 250 km of the sea from 583 to 755 mm on seed 42. 2026-10-08, C1a. **Moot at C1b**: the sea rains about Earth's 1,030 mm now, and the blur is a conservative Gaussian on the sphere (`SphereBlur`). 2026-10-08, C1b.
- **W3's convergence term rains water it never gathered (C1a).** `MoistureBudget.convergencePerCell` adds the departure wind's convergence to the rain rate, so the converging parcel loses it, but nothing brings the converging neighbors' water in: mass continuity's sink without its source. Switching it off wets the land beyond 1,000 km of the sea from 237, 168 and 285 to 279, 194 and 298 mm and the land within 10 degrees of the equator from 808, 977 and 1,121 to 852, 1,004 and 1,138, which is W3's 7% drier summer interior with its cause. Within 10 degrees of the equator the term averages -0.0008 to +0.0010 of the column per cell against the flat rain's 0.0196: it supplies no ITCZ. 2026-10-08, C1a. **Closed at C1b**: the term is gone. Its successor, rain at the air's own convergence through the four sides of each cell, was checked on its own against GPCP's equatorial band, failed, and is a control switched off (`ClimateConfig.convergenceRain`; the entry on the march's misses below). 2026-10-08, C1b.
- **The desert and the dry belt are ruled along rows by two latitude-only fields (C1a).** Air is not carried across a circulation belt's edge (`ClimateStage.marchRun`), and on the Earth-sized planet five of the six seasonal rain fields' largest row-to-row steps over land, and the sixth's second, sit exactly on those edges, 40.0 and 70.0 degrees in the warm half and 20.0 and 50.0 in the cold, at 2.8 to 3.6 times the median step; the annual field keeps the step at 50 degrees on 969495 and 7. And the belt factor (`ClimateStage.latitudeBandAt`, sharpened 2.18 times for the seasons) is clamped at `MIN_BAND` over 28.6 to 50.0 degrees in the warm half and 8.7 to 30.1 in the cold, so over 28.6 to 30.1 both seasons' rain and ground return run at a twentieth and the annual rate rises fourfold within 1.6 degrees either side. The desert biome's longest edges straight along a row, 330 km at 27.6 S on seed 42, 257 km at 34.8 N on 969495 and 346 km at 27.8 N on 7, sit on that strip's edges or on its flanks, where the annual rate climbs from a twentieth at 30 degrees to 0.54 at 35. The geometry guard holds the biome edges to the zonal control's ratios, which admits both. 2026-10-08, C1a. **Eased at C1b**: water crosses the belts' edges on the eddies and on a meridional wind that falls to zero at every edge, and the belts' factor reaches its floor without a kink. At 1,024 rows on seeds 42, 969495 and 7 the annual rain's largest row step is 1.8 to 2.0 times its median against main's 3.4 to 4.0, the seasons' 1.8 to 2.7 against 3.5 to 5.3, and the 250 mm isohyet's straightest edge along a row 267 to 276 km against 470 to 505; the desert's straightest is 274 to 366 km against 257 to 346, longer on 969495, at 9.8 N (`RainGeometryTest`, whose bar is main's until Earth's raster is in the repository: the entry below). 2026-10-08, C1b.
- **The ice-sheet share is a question about temperature, not rain (C1a).** The ice-sheet biome holds 1.77, 2.20 and 2.51% of the land's area on the Earth-sized planet (Earth 10.1%). With the year's rain raised to Earth's land mean (x1.6) the snow balance gives 2.05, 2.53 and 2.74%; five times the rain gives 3.2 to 3.7%, five times poleward of 50 degrees only 2.9 to 3.1%. With the rain as it is, 4 C colder gives 4.2 to 4.6% and 6 C colder 7.7 to 8.5%; x1.6 and 6 C colder gives 9.6 to 10.8%. The land poleward of 70 degrees, 6.7 to 8.2% of the land's area, has a mean annual temperature of -17.1 to -17.6 C and takes 16 to 19 mm. 2026-10-08, C1a.
- **`LakeWaterBalance.runoffShareOfRain` returns not-a-number for a vanishing positive rain.** Below about the potential evaporation over 3.4e38 the dryness overflows to infinity, `tanh(1 / dryness)` is zero and their product is not a number, which `coerceIn` passes through. No world is known to reach it; found by a probe that fed it the march's own first-lap rain. 2026-10-08, C1a. **Fixed at C1b**: worked in double, the infinite dryness's limit returned. 2026-10-08, C1b.
- **The march's misses against Earth, after C1b.** On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, weighted by area on the sphere, the march that closes its budget rains: land 913 to 1,316 mm against Earth's 756 (Trenberth and others 2007; 715 without Antarctica); open sea 851 to 1,178 against 1,032; the sea evaporates 1,301 to 1,472 against 1,143; the land returns 0.43 to 0.52 of its rain against 0.645; the atmosphere holds 19 mm against 24.7 and turns it over in 6.1 to 6.8 days against 8.9 (van der Ent and Tuinenburg 2017). Measured causes, not fixed (scope):
  - **The orographic term is most of the land's rain, and it grows with the grid.** `ClimateConfig.orographicStrength` rains a share of the column per step proportional to the climb, and a finer grid's rougher ground climbs more: 182 mm a year over the sphere at 256 rows on seed 42 against 363 at 1,024. It is the panel's knob and has no Earth source; the saturated column's own condensation on a climb (`ColumnWater`) is the thermodynamic half, and the two were meant to be measured against named ranges' windward-to-lee ratios before either moves.
  - **The land's return is low because its rain falls where it cannot be returned.** Half the land's rain falls where the potential evapotranspiration is under half the rain (windward coasts), where Budyko returns a quarter of it; Earth's land rain falls nearer a dryness of one. The same cause gave the C1a prototype's 0.30.
  - **The open sea evaporates too much because the column is dry.** The bulk formula reads the column's relative humidity as the surface air's; Earth's column holds about two thirds of its saturated water while its marine surface air stands near four fifths of saturation, so the surface deficit the formula sees is too large. A boundary-layer humidity from the column needs a vertical profile the march does not carry.
  - **The equatorial band.** The open ocean's zonal-mean rain peaks at 2,400 to 4,800 mm against GPCP's 2,920 (8 mm a day at 7 N; Adler and others), the column filling where the trades meet until it saturates. The convergence closure made it worse (6,800), and the moisture is carried on the surface wind where Earth's net column transport is the moisture-weighted wind's, smaller because the upper branch returns some of it.
  2026-10-08, C1b. **Superseded at C1b2**: the orographic term, the lifetime and the column's humidity at the sea are gone, and the misses that remain are the entry "The march's misses against Earth, after C1b2". 2026-10-09, C1b2.
- **The dry edges' bar is main's, not Earth's (C1b).** The review asked for the straightest dry-region edge on Earth's own Koppen raster (Peel, Finlayson and McMahon 2007; Beck and others 2018) as the bar for `RainGeometryTest`, read at this grid's 19.6 km cells. The raster is not in the repository and was not downloaded in C1b; until it is, the clause holds the change to main's figures. Also not done: a shifted grid, which the generator has no setting for (1,000 rows stands in for one). 2026-10-08, C1b.
- **The march's surface wind, its speed and its sun, all stand-ins (C1b).** The march carries water at the belts' 7.5 m/s east or west, with the belts' zonal speed constant up to their edges, so across an edge two air streams of different origin meet at full speed and the orographic term flips its windward side from one row to the next (the seasonal fields' pre-blur row steps of 4 to 6 at the edges). **The zonal wind closed at C1b2**: the belts' zonal wind is continuous through zero at each edge (`SurfaceBelts.zonalShare`) and the march carries water at each cell's own speed, so the reversal moves with the pressure field; what still draws rows is the entry "Fronts along the belts' factor". The land's potential evapotranspiration reads FAO-56's 2 m/s station mean for the wind at 2 m and Earth's land-mean transmissivity, 184.7 of 330.2 W/m² (Trenberth, Fasullo and Kiehl 2009), for the sun at the ground, so a desert's clear sky and a rainforest's cloud are the same. All three are the atmosphere's (the entry "Build the atmosphere"). 2026-10-08, C1b.
- **The belts' factor's floor has no Earth source (C1b).** `ClimateStage.MIN_BAND`, a twentieth of the rain's lifetime under the subtropical high, was kept as it stood; C1a's design guessed it inside a Saharan column's turnover of 110 to 365 days against 8.9 and left the figures to be checked. Reached smoothly now. 2026-10-08, C1b.
- **The ocean's wind stress still reads the belts' old meridional step (C1b).** `SurfaceBelts` gives the gyres the belts' slope as a constant across each belt, where the atmosphere's meridional wind is now a half sine, zero at every edge and at the equator. 2026-10-08, C1b.
- **The rain on the graphics card (C1b; built at W2g).** `GpuMoisture` marches every climate run's
  laps behind `MoistureAccelerator` and the acceleration switch, in mixed precision, held to the
  processor's rain within twice the coupled loop's settling bar and to its closure on its own ledger
  (`GpuMoistureTest`; docs/DESIGN_LEDGER.md, W2g). What is left of the entry is in the W2g entries
  below. 2026-10-18, W2g.
- **The card's lap waits on each column's slowest crossing (W2g, measured, not changed).** A step of
  the card's lap is as long as its slowest row's crossing: at 1,024 rows on seed 42 the average
  crossing evaluates its sinks 3.1 to 3.3 times in the boundary layer and 5.6 to 6.3 in the free
  troposphere, as on the processor, but the worst crossing of a step evaluates them 73 times at the
  median step and up to 100 (the long, calm crossings walked in up to 32 steps toward their
  balance), and the crossings are about 200 of a lap's 330 to 360 ms on the card. Fewer
  evaluations for those crossings would be a change to the crossing on both paths (a step rule
  that reaches the balance in fewer steps), not a device's. 2026-10-18, W2g.
- **The card's faces' solve and the wind's upload (W2g, measured, not changed).** Each step solves
  each queue's column twice in single precision by parallel cyclic reduction, about 15 us each at
  1,024 rows (60 ms a lap each), where a reduction of a few levels and the Thomas algorithm on
  the subsystems it leaves would do a third of the work; and the wind's sixteen fields a lap (134
  MB at 1,024 rows) cross to the card at about 1.2 GB/s through `glBufferSubData`, hidden behind the
  lap by uploading a stage of columns ahead of the sweep, where building the transport, the sea's
  transfer and the climb on the card from the four winds would carry half as much. 2026-10-18, W2g.
- **`EarthSizeGeometryReport` is at the edge of the cartography deep worker's heap (W2g).** In `:cartography:deepTest -Pstages=climate` it ran out of its 2 GB heap behind the tier's other three classes, on a tree whose processor path is W2f's to the bit; alone it passes in 11 min 33 s, as at W2f. Its worker's heap, or its order, wants a look before the next chunk that moves the climate. 2026-10-18, W2g.
- **The acceleration switch's sentence does not name the rain (W2g).** `Platform.acceleratedWork`
  lists erosion, the currents, the ice sheet and the export raster, which run "many times faster"
  on the card; the rain runs on it too since W2g, about two to three times faster a lap, which
  "many times" would overstate. The sentence was left alone rather than made to claim it.
  2026-10-18, W2g.
- **The marine inversion, re-measured on a march that takes its rain out (C1b).** `MoistureBudget.INVERSION_MEASURED_EFFECT` records 0.2% from the old march, a reservoir whose rate the lid held down; on a march that takes the rain out of the column the lid may bite, and `MoistureBudgetTest` prints the new figure. 2026-10-08, C1b.
- **The desert left the horse latitudes (C1b).** `GeographyAuditTest`'s band clause, asserted from Fix 3b, is a C1b known failure: pooled over the audit's worlds at 512 rows the desert's share of the 0 to 15 degree band's land is 2.95 times its share of all land, where Earth's is 0.27, and seed 42's 15 to 45 degree band holds 0.23 times it against Earth's 2.05. Measured causes, not fixed: in the warm half the belts' meridional wind converges from 10 to 25 degrees (the half sine peaks mid-belt, and the thermal equator stands at the tilt), so the subtropics take a monsoon's water in summer, and the orographic term rains it out of moist air on any climb; and the tropical continents' interiors are high dry plateaus some 900 km inland, which the march reaches with its water already rained out on the windward rise. The atmosphere's subsidence (the entry "Build the atmosphere") is what dries the horse latitudes on Earth, and the march has only the inversion's lid for it. `MeridionalWindTest`'s monsoon coast and `RainGeometryTest` print the figures. 2026-10-08, C1b. C1b2 restored the descent on every sink and measured the bands (the entry "The march's misses against Earth, after C1b2"). 2026-10-09, C1b2.
- **The ice after C1b.** The march that closes its budget snows on the polar land the water the old march's cold cap dropped, and the ice grew: the ice-sheet biome covers 8.6 to 10.0% of the land's area on seeds 42, 969495 and 7 at 256, 512 and 1,024 rows alike (Earth 10.1; main 1.8 to 2.5); `SnowBalanceTest`'s share, a count of the grid's cells that weighs the polar land several times over, reads 24.4% on its four seeds at 256 rows and fails its bar of twice Earth's, where by area it reads 7.86% against the control's 17.48%, so on the sphere the control sits inside the bar too and the guard wants a control that fails it (or the bar re-derived) when it is moved to area; the sheets stand 7.0 to 7.8 km at their thickest against Earth's envelope (`IceSheetTest`); 6% of the cold dry interior is ice (`SnowBalanceTest`, against 2%); the ice adds 2.9 to 3.1% of the standing water as parallel grid-bearing bars (`GlaciationCombTest`, bar 2%); the sheets cut a trough's depth into 36 to 45% of seed 718106's flat frozen country (`GlaciationLatticeTest`, bar 15%); and the geometry census's ice surface, measurable now on seeds 7 and 1234 at 512 rows, holds a crease and a round rim on each and a round rim on 99. All are C1b known failures; the brief measured the ice and left it. The thickness and the lattice are the ice's own physics (`GlaciationStage`'s flow law and scour, set when the sheets were a few percent of the land), the share is the snow's, and which to move first is the ice chunk's to measure: the snow's resolution dependence first, since a law cannot depend on the cell. 2026-10-08, C1b. The thickness is Glen's law's at C1b2 (the entry "The ice after C1b2"). 2026-10-09, C1b2.
- **The lakes on the wetter land (C1b).** The lakes take the annual runoff (`Runoff.annualRunoffMm`, Budyko against the march's potential evapotranspiration) and lose Penman's open-water evaporation, and the land rains more than Earth's and returns less of it (the entry "The march's misses against Earth"), so the catchments shed about twice Earth's runoff. C1b known failures: seed 59758's largest lake stands 1.10, 3.42 and 7.16 times the Caspian's share at 256, 512 and 1,024 rows, pooled over `OutletResolutionTest`'s six worlds 2.25 times it; two of `OutletIncisionTest`'s seeds start over the Caspian's share again and the notch takes their worlds' water to 0.68 and 0.76 of the control rather than under half; `LakeWaterBalanceTest`'s dry basin (217 mm of rain against 825 mm of open-water evaporation) holds 85% of its footprint against a bar of 50; `EarthLikenessTest` reads a lake-size exponent of 0.87 over 711 lakes against Downing's 1.06 and the drainage density peaking in humid country on seeds 42 and 99. Read as the rain's and not the lake balance's, since the largest lake grows with the grid as the orographic rain does; not separated further. 2026-10-08, C1b.
- **Dry branches add too little water to widen their trunks (C1b).** The drawn network's discharge is the annual runoff, which has no floor, so on seed 1234 at 512 rows 15.9% of confluences draw the trunk no wider than its larger branch: the branch's share of the trunk's water is under the float's last digit of the pen. A C1b known failure in `RiverWidthTest`. A pen that reads the storm weight (`Runoff.annualWeightMm`), which is what cuts the channel, or one with a floor on the ground, is the question; the discharge itself is right. 2026-10-08, C1b.
- **A world six degrees colder is no drier (C1b).** `AbsoluteRainfallTest`'s arid config (global mean 6 degrees colder, a glacial maximum's depth) carries 4.67% desert at 256 rows against the lush config's 5.26%, where Earth's glacial deserts were wider than today's; a C1b known failure. Why was not measured: the colder world's sea evaporates less and its air holds less, and the ice and the biome's thresholds move with the cold too, and which of them wins here is the question. 2026-10-08, C1b.
- **A pocket of water the ocean cannot reach survives the cut on seed 1234 (C1b).** `SeaLevelHistoryTest`: one body of 370 cells at 512 rows, under the enclosure cap, after the sea stage; which pass leaves it (the post-cut outlet, the lowstand or the ice) was not traced. A C1b known failure. 2026-10-08, C1b.
- **The march's misses against Earth, after C1b2.** C1b2 took out the three causes the entry "The march's misses against Earth, after C1b" measured: the column's rain is Bretherton, Peters and Back's (2004) relation to its relative humidity, so no lifetime is imposed; the sea evaporates against Dai's (2006) marine surface humidity, not the column's; and the climb condenses at Smith and Barstad's (2004) rate on the column's saturated share, with their two delays, so `orographicStrength` is gone. On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, on the sphere: land 471, 345 and 511 mm against Earth's 715 to 756; open sea 792, 822 and 708 against 1,032; the sea evaporates 872, 883 and 827 against 1,143; the land returns 0.68, 0.69 and 0.61 of its rain against 0.645; recycling 0.48, 0.46 and 0.44 against 0.40; the atmosphere holds 14.6 to 14.9 mm against 24.7 and turns it over in 7.8 to 8.4 days against 8.9, a result; desert 30.7, 39.9 and 39.4% of the land against Earth's BW 19.1 (Peel and others 2007). Measured causes, not fixed (scope):
  - **The sea evaporates a quarter less than Earth's** because the marine air stands at the sea's own temperature (the surface is 0.03 to 0.05 C over the air on average, where Earth's ocean is about a degree warmer than the air over it, which adds a fifth to the deficit the bulk formula sees) and the scalar wind is the belts' 7.5 m/s everywhere, where Earth's westerlies blow nearer 10. The column holds less water for it, and the sea and the land rain less.
  - **The land rains a third less than Earth's.** Bretherton's relation is the tropical oceans' monthly mean; over land the rain picks up at a lower column humidity and rises more gently (Ahmed and Schumacher's land against ocean; Schmidt and Hohenegger 2024 put the land's extra rain in the wetter tail of its humidity), and the extratropical land's rain is the storms' lifting, which a column-mean march has no term for. The land's columns run at 0.3 to 0.45 of their saturated water and rain little at that humidity; the climb's condensate is most of what they rain (152, 111 and 175 mm a year over the sphere against the column's own 16 to 24).
  - **The climb condenses on the column's saturated share, an assumption.** Smith and Barstad's source is for saturated flow; the march scales it by the column's water over what it holds at surface saturation (`MoistureMarch.HOLDABLE_SHARE`), so a column at half its holdable water condenses half the rate. Taken as the share of the time the flow is saturated; no source states it. Without the scaling the climb strips a dry column to nothing on every rise; with condensation only past surface saturation, the land rains 196 to 323 mm and 57 to 61% of it is desert (both measured at C1b2).
  - **The desert has not come back to the horse latitudes.** The desert's share of each band's land over its share of all land: 0 to 15 degrees x1.58, x1.27 and x0.90 (Earth x0.27), 15 to 45 x1.39, x1.37 and x1.56 (x2.05), 45 to 90 x0.25, x0.29 and x0.18 (x0.12); pooled over the audit's worlds at 512 rows 0 to 15 is x1.52, from C1b's x2.95. The belts' descent now slows every sink (the column's rain, the cloud's conversion and the convergence closure), as the brief asked; it is the deserts' total that moved, more than their place, because the land rains less everywhere. Without the descent on the cloud's conversion the bands read x2.06, x1.50, x1.00 / x1.18, x1.35, x1.54 / x0.13, x0.21, x0.12 and the desert 22.2, 32.6 and 33.3% (measured at C1b2), so the descent on the condensate does not place the desert either.
  - **The equatorial band.** The open ocean's wettest band takes 4,390 mm pooled at 512 rows against GPCP's 2,922; the convergence closure, switched on, takes 3,533, nearer (the entry "The convergence closure after C1b2").
  - **The march converges in 6 to 10 laps** to six thousandths of the land's rain, and costs 6.0 to 7.4 s a climate run at 1,024 rows against C1b's 3.9 to 5.8 and main's 2.3 to 2.9; the lag is the ground's return and the westward sweep's banking of what it trades across the zonal wind's reversals.
  2026-10-09, C1b2.
- **Fronts along the belts' factor (C1b2).** `RainGeometryTest`'s straight-front clause, a C1b2 known failure: the rain's longest front straight along a row, a doubling within the blur's width either side over land of 250 mm or more, runs 2,267 km at 50 N on seed 42, 2,681 at 50 S on 969495 and 3,761 at 50 N on 7, against a bar of 600 km, a quarter of the weather's wavelength; C1b's head read 1,147, 788 and 821. C1b2's continuous zonal wind takes out C1b's seam (the wind's sign flipping on a row at full speed); what holds a row now is the belts' factor on the rain, a function of latitude and season alone, which the restored descent multiplies onto the climb's condensate too: with the descent off the cloud's conversion the same fronts run 1,284, 1,045 and 828 km (measured at C1b2). The cure is a descent that answers the geography, the atmosphere's (the entry "Build the atmosphere"), or a thermal equator read off the model's own temperature column by column, so the belts bend over the continents. 2026-10-09, C1b2. **At A1-5** the factor is gone and the descent is the atmosphere's; the fronts stand (the entry "The fronts along a row after the belts' factor"). 2026-10-10, A1-5.
- **The convergence closure after C1b2.** On the march whose column rains at its humidity, the shipped march over-rains the ocean's wettest band (4,390 mm pooled at 512 rows against GPCP's 2,922) and the closure, switched on, takes 3,533, inside a quarter of GPCP's: `MoistureBudgetTest`'s clause that the closure is the worse of the two is a C1b2 known failure, and its clause that the closure over-rains is armed. The closure stays off: it is still an assumed rate, rain at the air's convergence, and not continuity. 2026-10-09, C1b2.
- **The ice after C1b2.** A sheet is Vialov's profile from Glen's flow law (n = 3) under its body's mean snow balance, with Cuffey and Paterson's (2010) rate factor weighted through Robin's (1955) temperature column over Pollack and others' (1993) continental heat flow, the bed held at the pressure melting point where Robin would pass it. At 1,024 rows on seeds 42, 969495 and 7 the sheets stand 1.39, 1.81 and 1.57 km on average and 4.39, 4.88 and 4.22 km at their thickest (Earth's Antarctica 2.1 and 4.8); at 512 rows `IceSheetTest`'s four worlds stand 4.7 to 5.5 km at their thickest, two over Earth's 4,776 m (a C1b2 known failure); the ice-sheet biome is 6.1 to 6.5% of the land against 10.1. Not done, each a figure the sheets would move by: no strain heating and no sliding (both would thin them), plane flow where a polar cap's diverges (2^(1/8) thinner), one dome per body where the snow falls unevenly, and the distances the jump flood measures in the equator's cell widths, so a body near the pole reads its east-west reach several times over. Vialov's dome is flat across its top, so near the divide of `IceSheetTest`'s reported world the flow is the margins' datums showing through more than the profile (64.5% outward at 72.4 degrees, a C1b2 known failure); the flow clause's control moved to seed 2, whose dome fills 80% of its disc. 2026-10-09, C1b2.
- **The drawing's constants on C1b2's gallery world.** The gallery's 12,000 km world is cold and dry on C1b2's rain: its closed forests a few thousand cells and its ice 59,000, so Scroll draws the steppe 165% of the way from desert to forest (`ClimateTintTest`), and a cone at the ninth decile of its land slope, 2.31, floors 39 of 360 faces under the sky (`ReliefShadingTest`); both C1b2 known failures, with why the slope moved not traced. The exaggeration's clause passes again and is armed. 2026-10-09, C1b2.
- ~~**A lake in two pieces (C1b2).**~~ Gone on A1-1's ground and the clause armed; the rule it exposed is untraced. `LakeBodyTest`: on C1b2's rain seed 1234's lake 71 and seed 99's lake 95 at 512 rows are each two pieces at one level, which L1's rule says cannot happen; a lake rule the rain exposed, not traced. A C1b2 known failure. 2026-10-09, C1b2.
- ~~**The climate's two seasons are both hemispheres' summer, then both their winters (A1a).**~~ Done at A1-1: the energy balance exports the calendar's July, January and the half-years about them (April to September, October to March, Peel, Finlayson and McMahon 2007) from its daily year, and the march, the belts, the pressure winds, the inversion, the sun, the sea ice and the snow balance read them; Koppen keeps each place's own warmest and coldest month, bit for bit as before, and the biomes read each cell's warmer half as its summer. See docs/DESIGN_LEDGER.md, A1-1. 2026-10-09.
- **A summer's contrast across a west coast is half of Earth's, and no larger than an east coast's (A1-1).** Measured as Earth's is read (`CoastContrast`: a month's sea-level temperature less its latitude's mean, the land's extreme within 2,000 km behind a coast against the sea's in front), seeds 42, 969495 and 7 at 1,024 rows read 7.6 to 11.5 C across subtropical west coasts in their July (and 8.0 to 8.8 across the southern ones in January) against Nakamura and Miyasaka's (2004) 18 to 20, and 9.4 to 15.3 across east coasts, where Earth's read 2 to 8 (their Fig. 2d); in January the mid-latitude coasts read -11 to -14 against Seager and others' (2002) -15 to -27. The contrast is the energy balance's land column less its marine column at that latitude and little else: the sea beside a subtropical west coast stands only 0.4 to 0.9 C under its latitude at its coldest, where the reanalysis puts the California and Canary Currents' air 6 to 10 C under it. Audited at A1-1 and not the causes: the columns' zonal exchange (the land column already swings 26.2 C at 30 to 40 degrees against Earth's interiors' 24 to 26, and the contrast equals the column gap) and the marine blend (it withholds 2 to 35% of the gap at the land's warmest point, 4 to 27% on most coast sets). What is missing, in order of size: the cold eastern-boundary sea, which the ocean stage's anomaly does not make (upwelling and equatorward advection under the highs, and the stratus over them: Nakamura and Miyasaka cite Klein and Hartmann 1993 for the stratus and Seager and others 2003 for the air-sea interaction that keeps the sea cold, neither read here); and the desert's own heat, since one land column carries wet and dry land alike and the Sahara's sensible heating is the same land as the Congo's. The first belongs to the ocean and to the atmosphere's marine-air and feedback chunks (the design's 4 to 6), the second to a land surface with its own Bowen ratio. `CoastContrastTest` records both clauses as known failures. 2026-10-09, A1-1.
- **The mixed layer is fifty meters all year (A1-1).** Since the sea surface takes its share of the sun, the water at 35 degrees swings 2.8 C from July to January on seed 42, against the 6 to 9 C `docs/GEOGRAPHY.md` gives for Earth's sea surface there, and the July marine air still stands 1.5 C over the water where Kara and others (2007) find the sea warmer than the air nearly everywhere. de Boyer Montegut and others (2004), which the constant cites, put the summer mixed layer at 20 to 30 m: a layer that shoals in summer would warm twice as far, and nothing here makes it. 2026-10-09, A1-1. **At A1-6c** the summer layer shoals to Kraus and Turner's depth under the heat the surface takes in, 20 to 23 m at 30 to 40 degrees in summer, and the water at 35 degrees swings 6.9 to 8.0 C in the north on the three standard seeds at 1,024 rows; at 60 degrees it swings too far (the entry "The summer mixed layer at 60 degrees is thinner than Earth's"). 2026-10-12, A1-6c.
- **The coast takes a quarter of the sea's anomaly and the sea's air all of it (A1-1).** The air over the sea now carries the current anomaly whole (Kara and others 2007), while `ClimateStage.applyMaritimeInfluence` still hands the land a blurred quarter of it, so the first land cell beside a cold current stands warmer than the air one cell offshore by most of the anomaly. W1 measured the corrected form making the coasts worse and recorded that the fix is a directed one along the wind; the atmosphere's marine-air chunk is where that wind will be. 2026-10-09, A1-1.
- **The perennial pack is five sixths of the winter pack, and the pole opens on the warmest month (A1-1).** The biome draws as sea ice the water frozen through its own warmest half-year, as before A1-1: 22.2, 20.6 and 26.5% of the sea on seeds 7, 42 and 1234 at 256 rows against a winter pack of 26.4, 24.3 and 31.2%, where Earth's minima are a quarter of its maxima (NSIDC: 6.5 and 15.5 million km² in the Arctic, 2.5 and 18.5 in the Antarctic). Read on the water's warmest month the shares are 8.2, 5.7 and 8.4%, Earth's ratio, but the pole's sea opens and a frozen stripe stands twenty degrees from it, because the energy balance carries no latent heat: a frozen column under the polar summer's sun warms past its melting point instead of melting its ice at it. The sea surface's sunlight is withheld from the frozen share of a band for the same reason. What would answer it is a sea-ice budget, growth in winter against melt in summer at the melting point, the sea's twin of the snow balance; and the stripe the pack's edge draws along a row is W1's finding still. 2026-10-09, A1-1.
- **The ice after A1-1.** The calendar's halves and the sea surface's sunlight feed the sheets more snow: the ice-sheet biome covers 9.2, 8.2 and 8.8% of the land on seeds 42, 969495 and 7 at 1,024 rows (6.5, 6.1 and 6.5 before; Earth's 10.1), and `IceSheetTest`'s four worlds at 512 rows stand 5.3 to 6.6 km at their thickest against Earth's 4,776 m (4.8 to 5.5 before), the C1b known failure's signature re-recorded; the share of the land's *cells* at 256 rows is 24.5% (`SnowBalanceTest`, recorded again with C1b's note that a cell count weighs the polar land several times over), and the ice's comb, the share of the world's water it adds as parallel bars, reads 4.19% on seed 718106 and 2.07% on seed 42 where C1b2 recorded 2.04% on 718106 alone. The flow clause's control moved from seed 2, whose sheet filled 17.7% of its disc on A1-1's first pass, to seed 17 (99.1%); on that pass, of the eleven seeds from 1 to 25 that fill a third, four passed the flow clause, where five of seven did at C1b2, and four read an indifferent bearing's outward share or less (seeds 4, 6, 23 and 24). The reported world's sheet no longer fills a third of its disc, so its C1b2 known failure is not read and the clause is armed on seeds 42 and 17 alone. Not traced. 2026-10-09, A1-1.
- **An ice-made lake drawn as a straight one-cell line (A1-1, rule 13).** With A1-1's larger ice, seed 718106 at 1,024 rows carries two lakes and seed 42 one that are a straight one-cell line along a D8 bearing (`GlaciationCombTest`), the defect K2 recorded and C1b2's ice had cleared: a trough cut down a flow path rather than a valley the ice found. The ice's comb grows with it: the share of the world's water the ice adds as parallel bars reads 5.33% on seed 718106 and 3.40% on seed 42, where C1b2 recorded 2.04% on 718106 alone (`GlaciationCombTest`'s known failure, re-recorded). Not traced; a known failure. 2026-10-09, A1-1. **TH1-1c:** it comes back as one such lake on seed 42 at 1,024 rows, on worlds whose rivers and lakes are routed over their channels (`ChannelFrame.routingSea`), where the build before that change held none; the ice adds 3.94% of seed 42's water as parallel bars (TH1-2c 2.69%, bar 2.0%). Recorded, not traced. 2026-10-26, TH1-1c.
- **The lakes after A1-1's ground.** The provisional climate's new seasons moved the ground, and two lake clauses C1b2 had armed fail on it, each recorded as a known failure and neither traced: seed 99's world at 512 rows keeps 0.59 of its water when its over-large lake's outlet is cut (`OutletIncisionTest`), and seed 1234's lowstand leaves 109 estuary mouths against 112 without it (`SeaLevelHistoryTest`). On the same ground C1b2's lake in two pieces is gone (`LakeBodyTest`, armed), and so is C1b2's seed 1234, where the annual mean separated the marginal band's wet and dry quarters better than the snow balance (`SnowBalanceTest`, armed; seed 99's band now holds too little land to read, and the clause asks three seeds of four). 2026-10-09, A1-1.
- **One world's coast projects further one way than its length allows (A1-1).** Seed 99 at 512 rows reads 0.94 against three of its own spreads, the four worlds 1.00 together (`GroundIsotropyTest`), as at K2 before C1b2 armed it; the ground moved with the provisional climate. A known failure. 2026-10-09, A1-1.
- **The biharmonic is not accurate within a few rows of a pole (A1-2).** `SphericalOperators.biharmonic` is the Laplacian twice. Equatorward of 80 degrees it converges at second order on the harmonics (l = 8, m = 0, 1, 3 and l = 12, m = 6: 1.9 to 2.0e-3 at 240 rows), but over the whole sphere the waves m = 1 and 3 stand 0.23 and 0.50 off at every grid and do not converge: a second-order Laplacian's first rows carry an error of the order of the field's own small value there for every zonal wave but the mean, and the second Laplacian multiplies it by `m^2 / cos^2(phi)`. It stays symmetric and never negative, so as the dry model's hyperdiffusion (Ting and Yu's 10^17 m^4/s) it only damps, and most where a pole cannot hold a wave; read as a tendency near a pole it is wrong. The dry model must either take it as dissipation only or regularize the polar rows (a polar filter, or a pole condition per zonal wave). 2026-10-09, A1-2. **Replaced at A1-3**: the dry model's scale-selective damping is a Laplacian of vorticity, divergence and temperature (`WaveDamping`), built from the operators that converge over the whole sphere, so the biharmonic is read nowhere; a fourth difference would also have coupled rows two apart, which the block-tridiagonal solve cannot hold. Fixing the biharmonic itself (a pole condition per zonal wave, `s = sin^m(theta) g` with `g` even) is open if a later model wants it. 2026-10-09, A1-3.
- **The dry model must show its winds and vertical motion converge on the atmosphere's grid (A1-2).** The grid's rule (`SphericalGrid.rowsForAtmosphere`) is proved for the forcing scales the guards read: the operators and the forcing path carry a Gaussian of the storm track's deformation radius, 970 km, to 1% at 150 rows on Earth's planet. The review's point stands for what the model makes from that forcing: the third vertical mode's deformation radius in mid-latitudes is about 100 km, and a response sharper than its forcing (near a critical line, in the boundary layer) would need more rows. A1-3 repeats the ladder on its own winds and omega before any guard reads them. 2026-10-09, A1-2. **Shown at A1-3** (`StationaryWaveReport`): with forcing spread on the ground (`WaveForcing.fromGround`), the winds, the 500 hPa omega and the surface pressure stand within 0.66% of the exact answer at 150 rows (extrapolated from the ladder 60 to 240 at second order), and within 0.4 to 0.8% for Gill's, Hoskins and Karoly's jets and Rodwell and Hoskins' benchmarks; the rule stands. Hoskins and Karoly's sharp-edged mountain read unspread on super-rotation (no critical line, the weakest damping) wants 200 rows for 1%. This discretization's modes are faster than the design's `N H / (n pi)` (95, 42 and 23 m/s at four levels), so at four levels the third mode's deformation radius in mid-latitudes is about 220 km, not 100. 2026-10-09, A1-3.
- **The atmosphere's grid is set by the coast's filter, not the operators (A1-2).** The four operators meet 1% on the storm track's scale at 4.2 rows per deformation radius (90 rows on Earth's planet); the forcing path needs 7.1 (150 rows), because the diffusion that holds a coast's step to 2% overshoot (0.8 coarse rows wide) costs a feature of 970 km a percent of itself unless the rows are finer. A looser bound on the overshoot, or a filter that rings less for its width, moves the grid; the bound's derivation (0.4 C on Earth's 18 to 20 C July contrast across a west coast) is the place to start. 2026-10-09, A1-2.
- **The atmosphere's remapping on the card is held to the processor and not yet used (A1-2).** `GpuAtmosphere` carries a field down and up within single precision's rounding (`GpuAtmosphereTest`), but nothing in the engine carries a field to the atmosphere's grid on the card: the pressure wind's smoothing carries each of a world's thirteen pressure fields down and up on the processor, the whole field and its wind 0.47% of a world (`PressureWindCostTest`). Measured at 2,048 by 1,024 onto 150 by 300 (`AtmosphereRemapCostTest`, `GpuAtmosphereTest`): the area mean 1.0 to 2.6 ms on the processor and 7.5 to 11.9 on the card with its upload, so carrying down stays on the processor, 0.28% of a world at the design's eighty updates; carrying one field up 14 to 38 ms on the processor and 20 to 48 on the card between runs, uploading the coefficients and reading the field back each call, so the card is not yet the faster path, and the processor's carry is 9.3% of a world at four fields an update. When the coupled atmosphere carries those fields, the card's path wants its buffers resident and the drag balance on the card beside it, so nothing is read back between them. The forcing's filter on the coarse grid measured 12 to 19 ms a field, 2.8% of a world at the same count, which is the coarse grid's 45,000 cells and not the map's: the dry model's to budget, starting with why four implicit steps on so small a grid take that long. 2026-10-09, A1-2.
- **A dry edge along a row on seed 969495 (A1-2, rule 13).** With the pressure smoothed and differentiated on the sphere, seed 969495's 250 mm isohyet runs 734 km straight along 42.6 N across a continent's interior at 1,024 rows (main 505), where the rain falls from 1,274 to 37 mm over twelve rows at every one of its columns: a zonal gradient the belts set, which the regional wind may no longer break up there: the Gaussian is 970 km east-west on the ground at that latitude where the cell-counted box was 715. The other two seeds' edges shortened (447 against 487, 407 against 470), pooled 529 against main's 487 (`RainGeometryTest`, a known failure). Untraced beyond that; the solved atmosphere's stationary waves are what should break such a band. 2026-10-09, A1-2. **Armed at A1-5**: the rain from the coupled atmosphere's vertical motion brings the pooled edge back under main's (`RainGeometryTest`). 2026-10-10, A1-5.
- **Only two seeds carry a marginal band for the snow balance's claim (A1-2).** `SnowBalanceTest`'s *at the same temperature, ice is where the snow is* reads the claim on each seed with a thousand cells or more of land at a summer of -6 to -3 C; seed 99 fell under it at A1-1 and seed 1234 at A1-2, so the claim is read on seeds 7 and 42 alone, where it holds (wet 99.4 and 100% iced, dry 0.0%). A known failure; the fixture wants a third seed with the band. 2026-10-09, A1-2. **TH1-1c:** no standard seed carries the band now (the recorded count moves from one to none), while the polar land's ice falls to 17.26% of the cells pooled (TH1-2c 20.48%, bar 20.2%), and that clause is armed. 2026-10-26, TH1-1c.
- **Two Earth-likeness clauses fail on A1-2's ground (A1-2).** `EarthLikenessTest`: humid country carries 1.01 to 1.03 times the channel per unit of land that semi-arid country does on seeds 7, 42 and 1234 (1.01 pooled), where Moglen, Eltahir and Bras (1998) put it below one; and the pooled lake-size exponent is 0.825 over 421 lakes against Downing and others' 1.06 +/- 0.15. Both passed at A1-1 and are recorded in the clause's known failure; the first stands within a few percent of its bar. Untraced. 2026-10-09, A1-2.
- **Four levels are not enough for the surface pressure (A1-3).** Against 24 equal-mass levels at fixed pressures (`StationaryWaveReport`, *the responses converge in the vertical*), the surface pressure of Hoskins and Karoly's 45 N heating stands 64% off (relative RMS) at four levels, 21% at eight and 4.5% at sixteen; Rodwell and Hoskins' monsoon 66%, 17% and 2.9%; their mountain 19%, 6.2% and 1.2%; the 500 hPa omega 20%, 7.8% and 1.7% for the heating. Where things lie does not move with the levels (the 45 N trough at +19 to +21 degrees, the monsoon's descent 4 to 8 degrees west of the heating, the super-rotation train's wavelength within 2 to 8% of 5,019 km on 2+BL, 4, 5, 8 and 16 levels); how deep they are does (that trough 1.79, 2.59, 2.18, 1.73 and 1.49 hPa). Four levels put the top layer's level at 125 hPa and carry no tropopause, and the gravest mode's speed keeps rising with the levels (79, 95, 119 and 175 m/s at 2+BL, 4, 8 and 16), as a continuous atmosphere's spectrum to zero pressure does. Before the coupled model reads the surface pressure: sixteen levels (cost below), or levels set by the tropopause with a sponge above it, measured the same way. 2026-10-09, A1-3. **At A1-4** the boundary layer runs on eight (`BoundaryLayer.LEVEL_COUNT`), 17 to 21% off twenty-four on the benchmarks' surface pressure where four were 50 to 65%; sixteen wait on the graphics path. 2026-10-09, A1-4.
- **The stationary-wave model wants a graphics path or fewer solves (A1-3, rule 8).** On Earth's coarse grid, 150 by 300, waves 1 to 100, with the machine's pool (`StationaryWaveCostTest`, audit tier, a world of 53.4 to 53.5 s at 1,024 rows, three runs): four levels factor in 30 to 53 ms and solve by back-substitution in 14 to 31 ms (162 MB of factors, read from memory each solve) or factor and solve at once in 37 to 43 ms; eight levels 219 to 224, 29 to 36 and 166 to 179 ms (692 MB); sixteen levels about a second a solve, factored afresh (2.9 GB of factors could not be kept). At the design's 8 factorings and 80 solves a world that is 2.9 to 5.4% of a world at four levels, 7.7 to 8.7% at eight and about one and a half worlds at sixteen, all over the measured exception's hundredth; a zonally varying drag solved by GMRES (the design's section 2.3) multiplies the solves by its iterations. The design's one-workgroup-per-wave block Thomas sweep on the card is the path; the chunk that couples the model decides its counts and builds it, held to the processor by a `GpuAtmosphereTest`-style comparison. 2026-10-09, A1-3. **At A1-4** the solves are cut to what a world needs: the basic state is the same in both calendar halves, so each wave is factored once and back-substituted for both halves' forcing, and no factor is kept between calls (`StationaryWaveModel.solveEach`); the ocean's stress and the climate share one boundary layer (`ClimateStage.atmosphere`), so a default world solves four (the erosion's two provisional climates, the glaciation's and the finished one), with no coupling loop until the rain heats the air (chunk 5). Measured (`BoundaryLayerCostTest`, audit tier, a world of 68.2 s at 1,024 rows in the same run): 340 ms a boundary layer at eight levels, of which 77 ms is the per-cell work on the map (carrying the pressure up and the drag balance, both halves), so 1.99% of a world in all and 0.45% on the map's cells, the latter under the measured exception's hundredth and held there by the test; the wave solve's 1.5% is the graphics chunk's, with the march's deferred kernel. 2026-10-09, A1-4.
- **No Hadley circulation in the dry model's basic state (A1-3, the review's point 7).** The prescribed state is balanced (Jablonowski and Williamson's `v = 0`), so the Hadley meridional wind's advection of the waves is not linearized about; the waves' vertical advection of the basic momentum, `omega dU/dp`, is kept. Earth's Hadley wind is 1 to 3 m/s against subtropical westerlies of 10 to 30 aloft, a tenth of the zonal advection there but the whole of it near the equator, where Lee and others (2013) found it carries the northern monsoons' signal to the southern highs. It enters with a basic state derived from the energy balance, with `V dX/dy`, `v dV/dy`, `omega-bar dX/dp` and the terrain's `V dh/dy` lift. 2026-10-09, A1-3.
- **Jablonowski and Williamson's jets have no trades (A1-3).** The benchmarks' realistic state is westerly at every level and latitude (zero on the equator), so Hoskins and Karoly's 15 N source puts its surface trough at -1 degree where theirs, on observed winter winds with low-level easterlies, is at -14; and Rodwell and Hoskins' descent at 35 N lies 5 to 10 degrees west of the heating (jets of 35 and 20 m/s) where theirs, on observed June to August winds, is 15 to 30 west, at 0.54 to 0.67 hPa/h against their 0.75 to 1. The 45 N trough and the super-rotation's trains, where the basic state is not the question, match. A climatological basic state with trades and the summer's subtropical easterlies aloft (or the energy balance's own) should be read against both before the coupled model is judged on its monsoons. 2026-10-09, A1-3.
- **Three of the dry model's sources were not opened (A1-3).** Ting and Yu (1998) and Lee, Wang and Mapes (2009) were refused by their hosts in this chunk, so their damping figures are the review's and the A1a design's reading; Rodwell and Hoskins (1996), whose idealized heating's extent their 2001 paper cites, could not be found, so the benchmark's ellipse (10 by 20 degrees) is a choice, stated in `WaveBenchmarks`. Held and Suarez (1994) was read through the ClimateMachine implementation, as the review did. 2026-10-09, A1-3.
- **The rain after the boundary layer: belts' rain factor, solved wind (A1-4).** Chunk 5 replaces the march's latitude-only belt rain factor (`ClimateStage.seasonalBand`, `MIN_BAND`) with the vertical motion; until then the march's sinks are the belts' while its wind is the solved one. Measured at 1,024 rows, seeds 42, 969495 and 7, before and after: land rain 421, 298 and 472 mm to 946, 835 and 911 (Earth 715 to 756, Trenberth and others 2007); sea rain 819, 847 and 736 to 596, 599 and 540 (Earth 1,032); desert 21.6, 30.1 and 28.3% of land to 8.4, 15.4 and 13.8% (Peel and others' 19.1). The cause is what W2's departure did and the solved wind does not: the belts alone (`pressureWinds` off) rain 1,140 mm on seed 42's land and 597 on its sea, and W2's thermal pressure, 2.48 hPa a degree of the half-year's whole departure from its row (the altitude's lapse and the weather noise in it), blew the continents' air out over the sea in winter; the dry model's land-sea heating makes 1.6 hPa (root mean square, 15 to 60 degrees, seed 42 July) against the terrain's 5.0. Ruled out on seed 42 at 512 rows (land 883 mm with the change): land's drag set to the sea's, 937; FAO-56's wind at its 2 m/s, 871; the sea's evaporation at the belts' 7.5 m/s, 912; no eddy pressure at all, 963. Earth's land rain is between the branch's and this; the vertical motion's descent and the marine air's cold seas are the two mechanisms still missing from the march. 2026-10-09, A1-4. **At A1-5** the factor is gone (`MIN_BAND`, `subtropicalDryness`, `seasonalBandSharpness`) and the march's sinks read the coupled atmosphere's vertical motion: land rain 885, 673 and 814 mm, sea rain 665, 725 and 622, desert 12.2, 20.7 and 21.3% of the land by area, by band x1.00/2.01/0.07, x0.77/1.60/0.20 and x0.59/1.74/0.18 (docs/DESIGN_LEDGER.md, A1-5). 2026-10-10, A1-5.
- **The dry model's boundary layer and the diagnosed one differ by their drags (A1-4).** The surface wind is the pressure's drag balance at W2's drags (5.8 hours over the sea, from Holton and Hakim's cross-isobar angle), and the vertical motion at the layer's top is its convergence over the model's lowest layer (125 hPa at eight levels): the three are one boundary layer (`BoundaryLayerTest`). The dry model's own lowest layer is damped by the surface stress, `rho C_D |V| g / dp`, 1.4 days, and its own convergence at the same interface follows the diagnosed one at r = 0.46 to 0.54 and 0.28 to 0.54 of its size, 35 to 65 degrees on the four standard worlds. The diagnosed layer's Ekman pumping is the stronger of the two by about the ratio of the drags, and by Holton and Hakim's Ekman layer (`w = zeta (K / 2f)^(1/2)`) at K of 5 to 10 m2/s about two to three times too strong; the dry model's is nearer it. Before chunk 5 turns the vertical motion into rain, one drag for the layer: either the surface's angle carried by a thinner layer, or the stress's rate for the wind the march carries. 2026-10-09, A1-4. **At A1-5** one drag, the surface's bulk stress on the layer's mass at each cell's own speed, for both (`BoundaryLayer.surfaceDragPerSecond`); what is left between them is the entry "The model's lowest layer and the diagnosed layer, after one drag". 2026-10-10, A1-5.
- **The prescribed basic state is not the season's (A1-4).** Jablonowski and Williamson's state is the same in both halves, westerly at every latitude down to the ground (8.4 m/s at 45 degrees at the surface), so the summer hemisphere's terrain makes stationary waves as strong as the winter's, and the trades' terrain is lifted by a westerly: three quarters of the eddy sea-level pressure is the terrain's (5.0 against the land and sea's 1.6 hPa root mean square, seed 42 July, 15 to 60 degrees). Its jets and the energy balance's agree in size: the thermal wind of the energy balance's own zonal-mean gradient from the ground to 250 hPa is 16 to 28 m/s at 30 to 60 degrees on seed 42 against the state's 19 to 26 (`BoundaryLayerTest`, *the prescribed jets*); deriving the state from the energy balance, trades and seasons and all, is the chunk after the moisture's. 2026-10-09, A1-4.
- **The subtropical highs stand ten degrees poleward and five hectopascals high (A1-4).** On the three worlds at 1,024 rows the dry atmosphere closes four cells over the sea at 15 to 45 degrees in the six halves (`BoundaryLayerEarthTest`, a report): seed 42 July at 42.6 N, 1,032.8 hPa, prominence 16.5 hPa, basin position 0.56; seed 969495 July at 43.8 N, 1,031.8 hPa, 9.0, position 0.69; seed 7 January at 37.8 S, 1,031.6 hPa, 15.0, position 0.51 (the branch's pressure, the belts' zonal mean with W2's departure, closed two, at 0.09 and 0.80 of their basins, prominences 4.0 and 2.0). Nakamura and Miyasaka's July cells sit near 35 N in the basins' eastern portions over 1,020 hPa. The ridge is the belts', which migrate the full ten degrees with the thermal equator (the design's risk 2), and the cells are mostly the terrain's; no winter-hemisphere cell closes. Latent heat is chunk 5's. 2026-10-09, A1-4.
- **One transient wind everywhere (A1-4).** The sea's evaporation and FAO-56's wind read the mean wind and the weather's gusts in quadrature, the gusts 4.23 m/s at every latitude (`BoundaryLayer.TRANSIENT_WIND_MPS`, from Archer and Jacobson's ocean mean and the belts' mean square), and land's 10 m wind is 0.58 of the sea's under the same weather (`LAND_ROUGHNESS_SHARE`). The storm tracks (chunk 7) should carry the transient part: Earth's is larger in the storm tracks and smaller in the trades. The ocean's stress reads the mean wind's `|V| V` alone, as the belts' always did. 2026-10-09, A1-4.
- **The sea's current anomaly does not force the atmosphere (A1-4).** The land-sea heating is the energy balance's own columns blended by the marine air's reach, without the currents' anomaly, so the ocean's stress and the climate solve the same atmosphere and the currents are not forced by a wind their own warmth made. Nakamura and Miyasaka's cold eastern seas, the other half of the subtropical highs' forcing, enter with the marine air and the ocean's feedback (chunk 6). 2026-10-09, A1-4. **At A1-6c** the shallow heating reads the anomaly over the sea, and the ocean's stress is solved in rounds with it (`OceanStage`, `BoundaryLayer`); its own part of the equatorial basins' east-west pressure is printed by `AirSeaEarthTest`. 2026-10-12, A1-6c.
- **A coast's step rings at the coarse grid's scale (A1-4, rule 13).** `CoarsePeriod` reads its standard error over lines since A1-4, each line against its neighbors within a coarse period, because one row's coast or front made a phase of its own when the error was counted cell by cell. Read that way, A1-2's continent step carried down through the forcing's filter and up again shows the coarse grid down the map, x1.095 against a bar of 1.071 (`AtmosphereRemapTest`, a known failure; along the map x1.005, and the smooth bump passes at x1.047 against 1.048): the 1.67% overshoot the filter leaves rings at the coarse grid's own wavelength. The boundary layer's pressure and vertical motion carried up through the same filters pass with room (x1.000 to x1.003 against 1.003 to 1.023). A wider forcing filter or a smoother step reading is the place to start. 2026-10-09, A1-4.
- **The 512 census after A1-4 (rule 13).** `GeometryGuardTest` records twelve violations on the four standard worlds against nine at A1-3: new are a right angle in seed 7's realm borders at (968,108), a right angle in seed 42's biome edges at (605,422), a side of seed 42's sea temperature anomaly 62 cells straight along row 247 at column 959 (the standing finding *the sea temperature anomaly runs straight along rows*, on the equatorial water the eddies' stress now drives), seed 7's ice surface with three arcs where it had one, and seed 1234's terrain contours with the arc its ice surface carries, moved to (835,50); seed 99's two ice arcs and its contour arc are gone. Untraced; the climate's new wind moved the ground through the provisional climates, and the ocean through its stress. 2026-10-09, A1-4.
- **The everyday tier's clauses the new ground broke (A1-4).** Recorded as known failures, each untraced: seed 42's shelf off east- and west-facing coasts holds 88% of its band against the clause's nine tenths (`ContinentalShelfTest`); the gallery cone has 37 of 360 bearings floored again (`ReliefShadingTest`, armed at A1-2); the four seeds' desert shares stand 1.46 times apart against 1.5 (`AbsoluteRainfallTest`, armed at A1-2); the land gives back 0.514 of its rain against Earth's 0.645, x0.80 (`RainAgainstEarthTest`, held since C1b2), with the wetter land. Armed: the land's rain against Earth's (x1.14, recorded at x0.55 since C1b2) and the engraving's slope floor (recorded since K2). The ice-flow control's seed 17 now holds 8 cells near its dome, under the third of its disc the clause reads, so the control takes the first of the clause's seeds whose sheet has a dome (`IceSheetTest`). 2026-10-09, A1-4.
- **The deep tier's clauses the new ground broke (A1-4).** Recorded as known failures, each untraced: seed 1234's windward flank multiplies its share of the stream-power law's rate by 1.54 under the 1.57 the law asks (`ClimateFedErosionTest`); the cold sample coast rains 501 mm with the currents on against 459 without, wetter where it should be drier (`CurrentFeedsRainTest`; the atmosphere does not see the sea's anomaly, and the march's evaporation does), armed since Fix 3b, and the warm sample coast 2.5% drier with them (40.6 to 39.6 mm), armed at A1-2; seed 42's sheet flows outward from its dome at 65.9% and 66.6 degrees off radial against the 67% and 67.5 the clause owes (`IceSheetTest`); seed 718106's largest lake is 2.09 times the Caspian's share of the map, the land being wetter (`OutletIncisionTest`, armed at K2); and the author's world at 1,024 rows holds one ruled bar of standing water (`StraightRunTest`, rule 13, armed since Q2). Re-recorded: the ice's comb of parallel bars at 4.19, 3.77 and 2.11% of seeds 718106's, 42's and 7's standing water (5.67 and 2.85% on two seeds before; `GlaciationCombTest`), and the over-large lakes' water falling from 1.67 to 1.45% on seed 718106 and 1.60 to 0.95% on seed 7 with their outlets cut, where seed 99 kept 1.16 of 1.55% before (`OutletIncisionTest`). Armed, each passing on A1-4's ground: the realized cut read under the Courant bound (`ClimateFedErosionTest`), no ice-made lake a straight line (`GlaciationCombTest`), the doubled slant moving both the deserts and the rain (`GridShapeTest`), the convergence closure no nearer GPCP's band than the shipped march (`MoistureBudgetTest`), the lowstand's drowned valleys pooled and no pocket of unreachable water on seed 1234 (`SeaLevelHistoryTest`), and two seeds or more starting with a lake over the Caspian's share for the notch to take down (`OutletIncisionTest`). The monsoon clause holds: pooled over the four subtropical continents at 512 rows the warm half blows +0.23 m/s onshore and the cold half -0.83 (the belts alone +0.79 and -0.25), the eddies' highs over the continents taking from the summer's inflow (`PressureWindTest`). 2026-10-09, A1-4.
- **The coupled loop's per-cell work wants the card, and the loop its fields kept there (A1-5, rule 8).** Each lap carries both halves' condensation down as heating, back-substitutes both halves, carries each half's pressure up and balances the wind on it, and carries its convergence down and its ascent up: 11, 88, 66 and 66 ms at 1,024 rows on the machine's pool, 64 laps a world (16 a climate run, four climate runs), 17.9% of an 88.2 s world in all and 10.4% on the map's cells (`BoundaryLayerCostTest`, audit tier, a known failure at "10%"; A1-4's head made a 65.0 s world in the same harness). The remap's card path exists (`GpuAtmosphere`) and was measured no faster with an upload and a readback a call (A1-2); the loop would keep its fields on the device between laps, with the march's deferred kernel. Where the heap is under 5.6 GB no wave's factors are kept and every wave factors afresh each lap (`BoundaryLayer.wavesToKeep`; keeping as many as an eighth of a test worker's heap holds ran the deep tier's 1,024-row worlds out of heap): with none kept a lap's solve is 0.60 to 0.72 s on two threads where with the factors kept it is 0.14 to 0.15, a lap about 0.75 s in all, so the test tiers' worlds cost more than the application's, and a 128-row world took 69 s on a test worker's two threads; the everyday tier took 44 to 48 minutes against 33, and the interface's world tests were given fifteen minutes where the default was one. The loop also needs more heap: a 1,024-row world generates in 1,344 MB where A1-4's head generated in 1,280 (one pair of seasons and one atmosphere held at a time; before that, more than 1,344), and the deep tier's 3.5 GB workers, which hold shared worlds beside the one being made, ran out of heap in one to four of its tests. Fewer laps, waves above the forcing's spread truncated, or a factorization shared by a world's four climate runs (it differs only by each row's land share in the drag) are the places to start. 2026-10-10, A1-5. **At A1-6a** a lap carries the heating down in 9 ms on precomputed vertical shapes, back-substitutes the latent heating alone in 52 on the dry part solved once a run, and carries the pressure up and balances it in 59 and the ascent in 56 on a planned evaluation; a world's four climate runs take 9, 7, 9 and 10 laps (the erosion's second starting where its first settled), 35 in all and 26.6 s of a 61.3 s world on seed 7 at 1,024 rows, so the per-cell work is 6.1 to 6.6% of a world over two audit runs and 9.7 to 10.3% in all (`BoundaryLayerCostTest`, a known failure at "7%"). Still over the hundredth; the card path is unchanged. 2026-10-11, A1-6a.
- **No entrainment at the boundary layer's top (A1-5).** The one drag is the surface's bulk stress on the layer's mass (de Roode and Siebesma's 2020 mixed layer with `k_top` = 0); their entrainment of the free troposphere's momentum, Stevens and others' `w_e` of 1 cm/s over a 500 m layer, halves the tropics' Ekman pumping in their Figure 6. In the dry model it is a momentum exchange between the lowest level and the next; in the diagnosed layer a relaxation toward the model's next level's wind carried up. Tried as a doubled drag it did not settle the loop (below), which the cloud's base did. 2026-10-10, A1-5.
- **The latent heating's base is the boundary layer's top, a level apart (A1-5).** Heated from the ground, the latent heating's half-sine put 29% of its peak on the 875 hPa interface, the top of the model's 125 hPa boundary layer, and the coupled loop did not settle: equatorial cells condensed four to five kilowatts a square meter (160 mm a day) under ascents of 50 to 75 mm/s, its residual standing at 5 to 9% for forty laps, relaxed or not. Started at the boundary layer's top (`BoundaryLayer.latentHeatingShape`) the heating's largest is 0.9 to 1.8 kW/m² and the ascent 7 to 18 mm/s. At eight levels the boundary layer is the lowest layer whole; Schumacher, Houze and Kraucunas's stratiform share cools below the melting level, which the half-sine does not carry. With finer levels the base should be the cloud's own (the lifting condensation level from the surface's humidity) and the profile their convective and stratiform pair. 2026-10-10, A1-5.
- **The march carries the whole column on the surface wind (A1-5).** The march's water is the column's, moved by the boundary layer's wind, so where the layer converges the column's whole water converges with it, about twice what the layer's own water would bring (a column of 50 mm against the 23 mm of 125 hPa at 18 g/kg). It sets the loop's feedback near one in the tropics: the plain iteration's slowest lap-to-lap ratio is 0.65 to 1.00 on the standard worlds. A two-layer march, the boundary layer's water and the free troposphere's on their own winds, is the structural answer. 2026-10-10, A1-5.
- **The model's lowest layer and the diagnosed layer, after one drag (A1-5).** With the bulk stress the drag of both, the model's convergence at the layer's top stands 0.63 to 1.61 of the diagnosed layer's root mean square (`BoundaryLayerTest`, bar a factor of two; the regression 0.39 to 0.92, A1-4's 0.28 to 0.54), correlated at 0.56 to 0.67 in the subtropics and 0.46 to 0.58 at 35 to 65 degrees. What is left is the model's own: its lowest level carries the basic state's westerlies' advection, `m U / (a cos)`, as large as the drag for the terrain's waves, and its row's mean drag where the map takes each cell's. The beta term, which no drag sets, is as large as Ekman's at the deformation radius under the stress's drag, so the convergence's size moves less than the drags' ratio: A1-4's two drags read 0.58 to 1.10 in the same clause. A diagnosed layer with the basic state's advection along each row would close it. 2026-10-10, A1-5.
- **The ocean's wettest band rains half of GPCP's (A1-5).** The open ocean's wettest two degrees take 1,471 mm a year pooled at 512 rows against GPCP's 2,922 (8 mm a day near 7 N), x0.50 (`RainAgainstEarthTest`, a known failure); in five-degree bands at 1,024 rows 4.0 mm a day within ten degrees of the equator on all three seeds, north of it on 42 and south on 969495 and 7. With it the convergence closure, on top of the ascent, stands nearer GPCP (1,735 against 1,437 mm; `MoistureBudgetTest`, a known failure); it stays off, since it would rain the convergence the ascent already condenses. The sea's evaporation (x0.73 of Earth's) is the band's supply and the marine air its cause (chunk 6). 2026-10-10, A1-5.
- **The tropics' land stays too dry (A1-5).** Desert by band at 1,024 rows x1.00/2.01/0.07, x0.77/1.60/0.20 and x0.59/1.74/0.18 on seeds 42, 969495 and 7 against Peel and others' x0.27/2.05/0.12: the subtropics are Earth's, the tropics carry two to four times Earth's share. The ITCZ's ascent reaches land at 7 to 18 mm/s but the trades' land between the thermal equator's two positions sits under the halves' descents in turn. Pooled at 512 rows 0 to 15 degrees x0.93 (`GeographyAuditTest`, C1b's known failure). 2026-10-10, A1-5.
- **The subtropical highs after the latent heat (A1-5).** Closed cells over the sea at 15 to 45 degrees at 1,024 rows (`BoundaryLayerEarthTest`): seed 969495 July 43.8 N, 1,030.6 hPa, prominence 9.0, basin position 0.72; seed 7 January 37.8 S, 1,030.4 hPa, 13.5, 0.51; none on seed 42 and none in a winter hemisphere (A1-4: three, at 37.8 to 43.8 degrees). The latent heat moved none nearer Nakamura and Miyasaka's 35 N: the ridge is the belts', and the prescribed basic state the same in both halves (the entry above). 2026-10-10, A1-5.
- **The summer's inflow onto the subtropical coasts (A1-5).** Pooled over the four subtropical continents at 512 rows the warm half blows +0.06 m/s onshore and the cold half -0.78 (A1-4 +0.23 and -0.83; the bar +0.10; `PressureWindTest`, a known failure): seeds 7, 42 and 99 blow on in summer (+0.29, +0.21, +0.12) and seed 1234's equatorial continent off in both halves (-0.22, -0.45). 2026-10-10, A1-5.
- **The fronts along a row after the belts' factor (A1-5).** With the latitude-only factor gone the longest straight front reads 2,369, 3,349 and 1,477 km on seeds 42, 969495 and 7 at 1,024 rows (A1-4 2,176, 2,223 and 2,060; bar 600; `RainGeometryTest`, a known failure). What holds a row now is the belts' own zonal wind and their zonal-mean ascent and descent, the Hadley cell's, in the boundary layer's convergence: zonal over the open sea, as the renders show. The basic state from the energy balance, and the storm tracks (chunk 7), are what should bend them. The 250 mm isohyet's straight edge, A1-2's known failure, is armed again. 2026-10-10, A1-5. **At F1** the cells rise at each longitude's own energy flux equator and the line no longer holds a row; what holds one now is in the entry "The fronts along a row after the circulation by longitude". 2026-10-12, F1.
- **The 512 census after A1-5 (rule 13).** `GeometryGuardTest` records sixteen violations on the four standard worlds against A1-4's twelve: new are arcs on the ice surface of seeds 42 (two, at (254,24)) and 99 (three, at (109,491)), seed 42's terrain contours' arc at (253,21) with its ice, a crease in seed 7's biome edges at (494,378) and in seed 42's sea temperature anomaly at (942,256); seed 7's ice arcs fell from three to one and the right angles in seed 7's realm borders and seed 42's biome edges are gone. The arcs are the ice profile's fans (the entry "The ice surface's arcs in the 512 census"), moved by the coupled rain's snow. Untraced. 2026-10-10, A1-5.
- **Beads in the subtropical sea's near-zero rain (A1-5).** Under the solved descent the subtropical open sea rains nothing in each half on long stretches of a row, and the year's rain there, tens of millimeters, carries a regular ripple along the row (on seed 42 at 256 rows the saturated column, from the air's temperature, swings by a millimeter over six to eight cells, about 1,000 km): drawn with logarithmic contours, a chain of rings along a row (seen in the chunk's renders of seed 969495 at 15 S). The app's rain views draw these values a hundredth of their scale apart and do not show it. The ripple is in the marine air's temperature, before the atmosphere; untraced. 2026-10-10, A1-5.
- **The everyday and deep tiers' clauses the new ground broke (A1-5).** Recorded as known failures, each untraced: seed 99's lake 17 in two pieces (`LakeBodyTest`, armed at A1-1); the gallery's land slope reading 0.07 against the engraving's floor of 0.06 (`ReliefShadingTest`, armed at A1-4); seed 7's cold-current coast sample gone, its water no longer 0.8 C under its latitude at 27 to 33 S under the ocean's stress from the new drag (`CurrentFeedsRainTest`; the clauses that read the coast wait for it); the lowstand's drowned valleys pooled at 1.36x against 1.5x (`SeaLevelHistoryTest`, armed at A1-4); the doubled slant moving no band's desert, the deserts being the solved descent's (`GridShapeTest`, armed at A1-4); the pooled largest lake 1.05x the Caspian's share, seed 42's at 256 and 1,024 rows over 1.5 (`OutletResolutionTest`, armed at C1b2). Re-derived by its own rule: `DeltaOutlineTest`'s straight bar, 1.1% between the square fans' 1.6% and the curved ones' 0.81%. Armed, each passing on A1-5's ground: the land's return against Earth's (x0.84), the seeds' desert shares 1.5 times apart, seed 1234's windward flank under the law, the cold dry interior's ice under 2%, seed 42's sheet flowing out from its dome, the 250 mm isohyet's row edge and the author's world's ruled bar. A test of three 128-row worlds outgrew the default minute and takes `PipelineTest`'s ten (`IceAcceleratorSwitchTest`). Under the deep tier's load `ScaleFreeTest` ran out of heap and `WorldDiskCacheTest` once read a different world from the cache's; each passed rerun alone. 2026-10-10, A1-5.
- **H1's ground under the coupled climate: the clauses the merge broke (M1).** Main's H1 (Earth's hypsometry) and G2 (the coast on the waterline) met the branch's coupled atmosphere at M1. G2 moved no clause outside the drawing's records; every clause below fails on the merged tree and, except where its entry says otherwise, passed on main at H1 and, wherever the branch's tiers ran it, on the branch at A1-5; none is traced to which half of the pair moves it. Each is a known failure under an "M1:" finding, with its figure in its signature. 2026-10-11, M1.
- **Lakes cover twice Earth's share of the land (M1).** Pooled over the five drainage seeds at 512 rows lakes cover 0.0238 of the land against Earth's 0.0111 at that cell area and an allowance of 1.5 times it (`GroundTextureTest`): seeds 42, 99 and 718106 hold 4.1, 3.5 and 2.6%, seeds 7 and 1234 0.6 and 1.0%. H1's filled sags are plains at their spill level, and plains at a spill hold the coupled rain; the over-large lake control in `OutletIncisionTest` reads one seed of six over the Caspian to begin with where it needs two, and its drowned basins below the cut pool 3.96 times the Caspian's share (seeds 42 and 99 at 2.7 and 2.4% of their land), the drowned interiors of H1's own entry ("The drowned crust lies in the interiors of the largest continents"). 2026-10-11, M1.
- **The lake balance's samples want re-picking (M1).** `LakeWaterBalanceTest`'s samples were scanned at H1 on main's climate: under the coupled rain seed 1's dry basin stays full to its spill (100% of it, wanted under 50%) and seed 10's wet basin falls below its spill (2,560 of 3,440 cells). The scan over seeds 1 to 48 on the 12,000 km planet, outlet notch off and one epoch, is the rule that re-picks them; at the coupled climate's cost it is a run of its own. 2026-10-11, M1.
- **No ice sheet fills a third of its disc near its dome (M1).** At 512 rows the candidates' sheets fill 31, 96, 41, 130 and 109 cells of the 513-cell disc about their domes (seeds 17, 718106, 59758, 7 and 42) against the third, 171, that `IceSheetTest` reads a dome by, so neither the flow clause nor its control has a dome to read. The sheets also stand thinner than on the branch (thickest 4,909 to 6,062 m against 5,683 to 6,388). 2026-10-11, M1.
- **The atmosphere has no grid for a small world (M1).** `IsostasyTest`'s synthetic belt is a world 200 km across, and the coupled atmosphere, which its erosion's climate feed now runs, sizes its grid to one row there: `SphericalGrid` refuses fewer than two (`BoundaryLayer.wavesToKeep` builds it). The branch's deep runs named the climate, which does not reach the plates' classes, so the class had not run since the atmosphere was coupled. The planet's size is to be an input; the atmosphere's grid needs a floor of its own, or the test's world an atmosphere that is not the planet's. 2026-10-11, M1.
- **The collision rate trails this model's denudation (M1).** With uplift off the belts lose 0.261 mm a year pooled over the five seeds at 512 rows (0.189 to 0.328), so the rock uplift Earth's 0.50 of surface uplift asks is 0.761 mm a year against the 0.738 `TectonicsConfig.collisionUpliftMmPerYear` carries, past the tolerance (`IsostasyTest`). Re-deriving the setting moves every world and is the generator's, not a merge's. 2026-10-11, M1.
- **Rain and water along a row and a line (M1, rule 13).** The deserts' straightest edge along a row pools 365.68 km against main's 311.00 at 1,024 rows, and the 250 mm isohyet's 496.21 against 487.33 (`RainGeometryTest`, the second armed at A1-5); the 512 census finds a biome edge running straight east-west on seeds 7 (63 steps at (825,133)) and 99 (75 at (230,60)) against the smooth natural bar of 60.9 (`GeometryGuardTest`, the new finding "a biome edge runs straight along a row"); standing water runs in a ruled bar on the author's world (298405) at 1,024 rows (lake 17, 36 cells at (1522,98), 23 cells along a line and a cell off it) and on seed 99 at 512 (lake 1, 34 cells at (44,12)) (`StraightRunTest`, armed at A1-5); one ice-made lake on seed 42 at 1,024 rows is a straight one-cell line (`GlaciationCombTest`). Untraced. 2026-10-11, M1.
- **The clamped incision leaves a channel cell below its receiver again (M1).** One cell each on seeds 718106 and 7 (`ReceiverClampTest`). K2's cell on seed 7 was never traced to a numerical cause, and its return is a finding to trace rather than a figure to keep; recorded so the tiers run. 2026-10-11, M1.
- **The basins' accounting at the float's last place (M1).** A closed basin of six cells in dry country on seed 1234 is handed 0.761 mm-cells where 0.0168 reach it (`LakeBodyTest`), 1.5 of the float's last places at the map's largest runoff (5.74e6 mm-cells), where the clause allows one. Whether the floor should be the two sums' two places or the accounting double-counts is not traced. Seed 42 also holds one lake of eight cells in two pieces (lake 190). 2026-10-11, M1.
- **The land returns less of its rain than Earth's (M1).** The ground's return over the land's rain pools at 0.506 against Earth's 0.645, x0.78, past the quarter either way (`RainAgainstEarthTest`, armed at A1-5); 0.46 to 0.54 by seed, the land rain 734 to 1,005 mm. The pooled tropical desert band stands at x1.07 against Earth's x0.27 (`GeographyAuditTest`, recorded on both sides before, at C1b and at H1; the horse latitudes' clause is split from it again and asserted, as at H1); seed 7's cold-current coast, recorded at A1-5 as gone, is back but 78 km of it against the sample's 117 km (`CurrentFeedsRainTest`). 2026-10-11, M1.
- **Closed 2026-10-19 by Site 7.** *The site's data frame frames sea.* `SiteImagery.DATA_FRAME_WINDOW` had been framed on a south-western peninsula of seed 718106's, whose land covered 15% of the frame on H1's ground, so the rainfall layer was clear over 85%, the currents' over 13.5% and the rivers and lakes covered 0.43%. The page's world is now seed 42 and the frame is 1500,1440: land 62%, the rainfall layer clear over 36.3%, the currents' over 61.9%, the rivers and lakes covering 1.59%, and the two clauses of `SiteAssemblyTest` that carried the known failure are plain assertions. 2026-10-11, M1.
- **The ice surface's arcs in the 512 census (A1-2, rule 13).** `GeometryGuardTest` finds a circular arc on the ice surface of seeds 7 (154.5 at (589,461)), 1234 (124.4 at (734,24)) and 99 (two, at (998,22) and (181,24), the first also in its terrain contours), recorded as known in `GeometryExpectations`; A1-2's wind moved the provisional snow and so the sheets. The arcs are the one-profile-per-source fans X1b handed to X1a. 2026-10-09, A1-2.
- **A lake fan outlives its lake, and what it leaves is a sill.** On 718106 at 2048 the deposited world holds 23,362 cells of standing water (graded) and 24,421 (ungraded) against 20,998 with no deposition at all, and the window where deposition ponds the most - `[48,400,203,650]`, found by `BayHeadDeltaAuditTest` - holds one lake of 1,038 cells the no-deposition world does not have. `DepositionLog` says its shore is ringed with lake-fan spoil, and a render of the log's mechanism over the window (looked at during T4, not kept) shows that spoil lying in a ring well outside the present shore. The reading of that picture, which is an inference and not a measurement: the rounds ponded a far larger basin there, fans were built into it, the basin's rim was cut and it drained, and the spoil laid across its floor was left standing across the hollow in the middle. A fan is stopped two pond depths short of the surface it is built toward (`HydraulicErosion`, the lake inflow branch) so that every cell it touches is still water afterwards, and that is true of the surface it was built toward and not of the one the basin drains to later; sediment sits in its own array until `settle` adds it to the terrain at the end, so the per-round breaches lower the rock under it and not it. Nothing forbids cutting it afterwards: the closing breach is blind to mechanism and `openMouths` cuts any spoil under a drawn course, so what preserved these lakes is one of their limits - the closing breach's stream power, floor and reach, or `openMouths`' discharge threshold, which a small basin's outflow does not meet - and which one is not yet measured. The graded rule has no say in any of it, which is why the two settings hold nearly the same water in that window (3,699 and 3,687); over the whole world they make fourteen and thirteen lakes the no-deposition world lacks, 5,600 and 6,100 cells, and the audit case prints, for each, the gross deposition on its shore by mechanism. The audit's water clause is therefore printed as a census and not asserted. What would answer it: find which limit preserved the lakes (a round-by-round trace of one basin's spill and floor), then either stop a fan short of the floor of the basin's outlet rather than of its surface or give the closing breach a drained basin's former discharge, and measure whole-world standing water against the no-deposition world on both authored seeds at 1024 and 2048. With it, a discriminating guard for the graded rule itself, which no per-merge test has: a controlled channel whose upstream margin leaves the ungraded rule headroom to deposit and the graded rule none, shown failing by forcing the graded branch to a zero grade. Whole-world standing water on deposited worlds has stood at or above the no-deposition figure since E6 (1.04x and 1.16x at 1024 then; 1.26x and 0.99x at 1024 and 1.11x and 1.16x at 2048 on the 3.2 tree), so this is not new, only named. 2026-09-22.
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
- **A ring of standing water is not a measurement that tells graded aggradation from flat.** E6's
  discriminating guard counted water lying in a circular band inside a window the author had
  cropped by eye round seed 718106's southern rift, where reverting the `headroom` unit muddle by
  hand had put 563 cells of it and closing the muddle none. F35 moved every world above 512 and the
  crop stopped pointing at the rift: by 2026-09-14 it held no standing water at all in any of the
  three worlds the case generates, so its own control read nothing against nothing and the case
  failed on the clause that says so. T3 replaced the written-down window with a finder — the
  window of the same size holding the most ringed standing water on the ungraded world — and that
  did what it was meant to for the two clauses with a control: the ungraded valley now holds
  **1,218** cells of standing water against **1,118** with no deposition at all, and the graded one
  **957**, so the claim underneath the shape is measured again. It did not rescue the ring count.
  In the found window, `[896,144,1051,394]` at 2048, the ungraded world holds **275** cells of
  ringed water and the graded world holds **275**, and they are **the same 275 cells** — so what
  the detector points at is a curved lake both settings make, which is the false positive
  `BayHeadDeltaTest` already records over the whole world at 1024, where every long curved lake
  fits a circular band well enough to be counted as one. Searching the map for ringed water walks
  into it by construction, because the ringest body on a map is whichever lake happens to be most
  crescent-shaped. A window found by what the artefact leaves *and only on the world that has it*
  would be a window fitted to the answer, so the count is printed with its overlap beside it and
  nothing is asserted on it. What would earn the clause back is a measurement of the shape that a
  natural lake cannot satisfy — concentricity with the aggrading channel's own outlet rather than
  with any centre at all is the obvious candidate, and the author's crescents are on record as
  scoring nothing against the mouth, so it wants the fitted centre compared against the mouth and
  a bar derived from the difference. 2026-09-21, T3.
- **The sheet's surface envelope measures straight lines, not distances through the ice.** I3 made
  the surface the lower envelope of the plastic profiles rising from every margin point, which is
  the yield condition's own solution and is what took the facets and the ruling off the flank. The
  distance in it is the straight line to the margin cell, and a straight line is free to leave the
  ice: on seed 878210 at 1024 a cell whose nearest margin is 250 km off is governed by one 800 km
  away across open water, because that one stands at the waterline and the near one stands on a
  3 km massif. The envelope can then only under-state a dome, never over-state it, which is the
  safe direction and is why it was left; the honest quantity is the geodesic through the ice, and
  the tool for it is a marching solve rather than a jump flood, whose whole point is that it
  measures to a real cell and not along a path. Worth doing before any claim is made about how
  thick a sheet with a ragged coast stands. 2026-09-21, I3.
- **A balance of nothing still decides a biome and a permafrost zone.** I3 gave the frozen mask a
  floor at the arithmetic's own precision, `SnowBalance.SMALLEST_MEANINGFUL_BALANCE_MM`, and the
  biome classification reads the same predicate. What is not settled is the ground *between* that
  floor and anything Earth would call a glacier: on the reported world 6,164 frozen cells carry a
  balance under 1 mm a year and 12,446 under 20 mm, against the 21-23 mm a year measured at Vostok
  and Dome A, which are the driest places on Earth that sustain a sheet. Raising the floor to an
  Earth figure would take about a third of that world's ice, which is a change to the ice share
  every world is judged on and belongs in a chunk that re-derives it rather than in a defect fix.
  2026-09-21, I3.
- **The dome clause's own gate refuses a neighbourhood that is plainly one.** `IceSheetTest`
  reads its radial-flow clause only where the ice near the dome fills a third of the disc
  `NEAR_THE_DOME_KM` describes, which I1 derived as "where a neighbourhood is still a
  neighbourhood" rather than from any measurement. On seed 878210 at 1024 that refuses 3,076 cells
  — 26.9% of the 11,440 a 1024 disc holds — on a sheet whose flow is the best of the five worlds
  the class measures, 86.8% outward at a mean 44.3 degrees off radial, where an indifferent bearing
  gives 50% and 90. A share of a disc is also not scale-free in the way it looks: the same sheet on
  the ground fills a smaller share of a disc that holds four times as many cells. What the gate
  wants is a shape test — whether the neighbourhood is round or an arc — and not a count.
  `LEAST_SEEDS_WITH_A_DOME` went from two to one because of it. 2026-09-21, I3.
- **Four worlds are not a sample for an outlet's depth.** I3 turned `IceSheetTest`'s fjord clause
  into a finding with a floor at 0.9 of Sognefjord, because the deepest outlet over the four
  audited worlds now asks 1,255 m against the 1,308 the bar is, 0.96 of it. Sognefjord is a
  measurement of Earth and did not move; what moved is the ice, for two reasons that are both
  corrections. The question the clause is really asking — can a sheet of this kind deliver enough
  ice to an outlet to cut a fjord — wants more worlds rather than a lower bar, and the pooled
  maximum over four is a statistic with one observation in it. 2026-09-21, I3.
- **An export is bounded by the heap, and the graphics card has memory of its own.** The packaged
  application's heap is a share of the machine's memory (three quarters), which lifts the fixed
  12 GB wall an 8192 export hit, but the fields of an 8192 world still all live on the heap at once.
  The device already holds a field for the length of a stage (erosion, the ice, the ocean, the
  raster); keeping the world's fields resident in graphics memory between stages, or generating in
  tiles, is what would let an export outgrow the heap. Whether 8192 completes in 24 GB wants
  measuring first. 2026-09-20.
- ~~**The render records are pinned in two places and the regenerator only writes one of them.**~~
  Closed by R1, 2026-09-21, and confirmed on the merged tree. `PenAndInkTest.RECORDED_STYLES` is a
  getter onto `RecordedRenders.STYLES_AT_512` now, so the file whose KDoc calls itself "the one
  place a chunk that moves the ground re-takes them" is the one place, and `RegenerateRecordedRenders`
  writing it is enough. The long per-chunk history comment that says *why* each re-take happened
  stays on `PenAndInkTest`, above the getter, because that is where a reader of the guard meets it.
- **Erosion's rule for a river is its own, and is not the network the map draws.**
  `HydraulicErosion.DRAWN_RIVER` picks the mouths the distributary pass cuts grooves at, and it is
  a share of the land's water - 0.0006 of it, on an accumulation whose weights are rainfall. Since
  R1 a watercourse is drawn where `ChannelInitiation` says the ground can be cut, which is an area
  times a gradient in square kilometres, raised by the plant cover and held off ground that never
  thaws, and the two rules answer different questions. Erosion cannot read the other one cheaply:
  the criterion is parameterised by `config.rivers`, which is chosen long after erosion runs, so
  reading it would put `rivers` into erosion's reuse guard and let a river setting re-cut twelve
  rounds of valleys. The constant says all of this where it stands. What is *not* known is how far
  apart the two networks are at a mouth - how many wet-country trunks the groove pass cuts that the
  map does not draw, and how many dry-country ones it misses - and that is a measurement nobody has
  taken. 2026-09-22, S3.

- ~~**Seven guards are red on terrain S3 moved, and none of them is a bar that can honestly be
  lifted.**~~ Closed on the merged tree, 2026-09-22, and none of the seven turned out to want a
  lifted bar. The chunk's own defect - the cover counted twice against an erodibility already
  calibrated on vegetated catchments - was fixed by spending the factor relative to its own land
  mean, and denudation off an active belt went **0.271 -> 0.189 -> 0.218 mm/yr** (see the ledger,
  S3). What was left was a world that is genuinely a different world, and the seven cases sorted
  into four kinds. **One was a derivation, not a pin**: `IsostasyTest` holds
  `TectonicsConfig.collisionUpliftMmPerYear` to Earth's collision surface uplift plus what this
  model's own rivers remove, and the second term is re-measured on every run, so the rate follows
  it - 0.77 to **0.718 mm/yr**, with the Andean, arc and rift-shoulder rates keeping England and
  Molnar's ratios at 0.287, 0.101 and 0.043. **Two were recorded figures and were re-taken with
  the reason**: `GroundTextureTest`'s quarter textures to **65.7 and 110.4 m** from 65.2 and 115.9
  (the plains a little rougher because dry lowland now draws the least water, the ranges a little
  smoother because high ground draws the most and is shielded by its own cover, and because a belt
  races a gentler uplift), and `LakeWaterBalanceTest`'s dry basin to **50%** from 45% (at 81 mm a
  year that catchment carries the least water on the map, so its floor is the least incised and
  the same balance level covers more of it). The highest-quarter clause was a second red standing
  behind the first, at 110.378 m against a bar of 115.9, and is re-taken with it. **Two were
  single-grid control comparisons and are pooled now**: `StraightRunTest` reads 422 ruled runs
  against 521 over the four standard seeds where one seed's margin has been a single run either
  way, and `OutletIncisionTest`'s sill clause reads **0.0531% of land against 0.0904%** over five
  seeds where 718106 alone has gone the wrong way by thirteen ten-thousandths of a per cent.
  **Two became findings**: `IceSheetTest`'s outlet depth, printed against Sognefjord because an
  outlet deepens a pre-glacial valley and these sheets stand over the dry interiors the rain-fed
  rounds cut least, with the clause that the sheet feeds its outlets at all kept as the guard;
  and `FlatCourseTest`'s census, which has read 2 against 1, 4 against 4 and 1 against 5 on three
  re-cuts of the same four worlds and is asserted at 2048 in `FlatCourseAuditTest` instead.
- **The ice outlets ask for 0.72 of Sognefjord and what would settle it is more than four seeds.**
  The deepest cut asked for over the four standard worlds is 936 m against Sognefjord's 1,308, and
  it was 1,255 before the hydraulic rounds read the climate. The mechanism named above is
  plausible and unmeasured: an outlet trough deepens the valley the rivers left, a sheet grows over
  a cold interior, a cold interior is a dry one, and the rainfall weight gives dry ground the least
  water. What would turn that into a measurement is the correlation between a sheet's own
  pre-glacial dissection and the trough its outlets cut, over more worlds than four - the same
  sample problem the ice share carries, which GEOGRAPHY.md records. 2026-09-22, S3.

- ~~**Erosion does not read the vegetation, and the field it would read is sitting there.**~~ Done
  by S3, 2026-09-21. The provisional climate march W4 named as the prerequisite is in
  `HydraulicErosion.provisionalWeather`, and the density it computes scales the incision in `cut`
  exactly as W4 guessed it would: `1 - VEGETATION_SHIELDING * density`, with the half from
  Istanbulluoglu and Bras (2005) carried at the constant, and spent *relative to its own mean over
  the land* so that an erodibility already calibrated on vegetated catchments is not asked to carry
  the cover twice. Checked cell by cell against the first round's own arithmetic on four seeds at
  512: right to within 7.7e-08 on every one of the ~92,000 cells a seed leaves unclamped, with the
  factor running 0.577 to 1.295 and averaging 1.000000 over the land. Only the hillslope cut takes it;
  the outlet notch and the distributary grooves cut through days-old spoil with nothing growing on
  it. H3's half of the field - erodibility by rock and by age of crust - is still open.
- **The canopy darkening was sized for a step and is now spending its range on differences nobody
  can see.** `ClimateTint.CANOPY_DARKENING` is a twelfth, derived when the canopy was one figure
  per biome and the only question was whether a wood read as darker ground than the plain beside
  it. The canopy is a continuous field now, so most of the range is spent on differences of a few
  hundredths: across five worlds W4 measured about 30% of pixels moving between the table and the
  field, by a mean of 1 channel of 255 and at worst 13-17. The step across a woodland boundary
  fell from 0.682 to 0.044 in the *field*, which is the claim, and in the drawn ground that is
  under a colour step. Whether a twelfth is still the right figure once the quantity under it is
  continuous is a question for V1 and wants the derivation re-done against a picture rather than
  the constant nudged. 2026-09-20, W4.
- **Budyko's evaporative fraction is the wrong shape for the march's ground return, and the right
  shape is not known.** W4 offered `VegetationDensity.density` in place of
  `MoistureBudget.groundWetness`'s rainfall proxy and measured 26.5% continental recycling against
  the proxy's 32.7% and Earth's 30-45%, so the proxy stayed. The diagnosis is that the two are
  different integrals: Budyko's fraction is the share of a *year's* evaporative energy the water
  supply meets, and the march wants the share of a *parcel's* passage the ground under it can
  supply in the hours it takes to cross a cell. Over dry and cold ground the annual figure is the
  smaller, which is why the continents give less back. What would close it is a return written on
  the parcel's own timescale - soil moisture with a store and a drawdown, rather than a ratio - and
  that is a change to what the march integrates rather than to which field it reads. The switch is
  `ClimateConfig.vegetationRecycling` and `MoistureBudgetTest` re-measures both numbers on every
  audited seed, so whoever opens this starts from figures rather than from this paragraph.
  2026-09-20, W4. **Answered at W2d**: the proxy and its switch went at C1b, where the return became Budyko's
  share of the cell's own year of rain; W2d measured that curve on Earth's fields (it gives back
  Rodell's share on Earth's rain) and put a store and a drawdown where the year meets its halves:
  each half gives back its share of the potential as far as its rain and FAO-56's root zone, 180 mm,
  supply it. The store was not what kept the continents dry; the entry "The land gives back less of
  its rain than Earth's" above has why. 2026-10-17, W2d.
- **Permafrost covers 2.10 times Earth's share of the land, and it is the tundra entry wearing a
  second hat.** Pooled over seeds 7/42/1234/99 at 512 the permafrost zones take 35.7% of ice-free
  land against Earth's 17% (Zhang and others 1999), running 7.7 to 59.9% by seed. The mask is a
  threshold on the annual mean and this map's land stands 1200-1700 m above its own sea against
  Earth's 840, so a lapse rate of 6.5 C/km takes three to five degrees off nearly every land cell -
  the same cause GEOGRAPHY.md records for half the land being tundra, and the same fix, which is
  S2's hypsometry. Nothing in the permafrost model should be moved for it: the cold end of each
  published band is already taken. What would settle that it is the hypsometry and not the
  thresholds is re-measuring this share on a world whose land hypsometry has been brought to
  Earth's, which cannot be done until there is one. 2026-09-20, W4.
- **Koppen calls some of the continuous-permafrost ground forest, and nobody has decided whether it
  should.** `VegetationDensityTest` measures the disagreement between the two classifications of
  the same cell and holds it under a quarter of the zone; the density caps those cells at two
  fifths so anything reading the *field* is answered, but the Biomes view still draws taiga over
  ground whose active layer is too shallow to root one. Teaching `classify` to read the mask is a
  one-line change and a redesign of the cold end of the classifier at the same time, which is why
  W4 reported the figure instead of making it. Whoever opens it should decide against Earth first:
  the Siberian larch forests stand on *discontinuous* permafrost, so the question is only about the
  continuous zone and is narrower than it looks. 2026-09-20, W4.

- **The largest lake in the land is 1.12 times the Caspian's share once the grids agree.** The same
  cause: with the plate seeds resolution-free, `OutletResolutionTest`'s six worlds are the 512 world
  at three sizes rather than six unrelated ones, and **59758 at 2048 reads 1.84 times the Caspian's
  share of Earth's land**. Pooled over all six the figure is 1.12; over the five without it, 0.98.
  The Caspian's share is an Earth figure, so the pool asserts the five and that one world is printed
  with Earth's figure beside it and carried as a finding. Note the shape of it before diagnosing:
  the 512 figures did not move at all (59758 1.55x, 42 0.67x, both as on main), so whatever this is,
  it is something the finer grids resolve — which is the same sentence I2's trough needed, and may
  or may not be the same mechanism. 2026-09-19, F35. Measured again 2026-09-23 (Audit III C-I1):
  59758 at 2048 reads 0.82 times the share and the world is back in the pool, which reads 1.13
  over all six (59758 at 512 alone 2.09) and runs as a known failure; the lake is no longer the
  finer grids' but the pool's.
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
- **The post-cut outlet takes a deep sill down in one bite, and the slot it leaves is drawn as
  water.** F30's second body, on the tree as it stood at 00b13fe; S2b's flood repair has since moved
  the drowned basins this was measured on and both of F30's canals are gone with them, so the numbers
  below are a record of the mechanism rather than of anything on the map today. The mechanism is
  untouched and will do the same thing again wherever a drowned basin has a deep sill. On seed 364673 at
  2048 the *first* pass of `SeaLevelStage.drainDrownedBasins` takes a sill standing about a
  kilometre above the waterline down to the basin's own floor over 75 cells at once — 1,652 cells
  cut on that pass, the whole reach left at one level falling only by the notch's own gradient —
  because `HydraulicErosion.breach`'s `dropRelative` is capped by `level - floor`, the basin's whole
  depth, and F22's `outletFallToTheWater` gives a drowned sill the entire drop to the water as its
  slope, so the stream power comes out larger than the cap. What the map then shows is a canal of
  open water one cell wide and 440 km long, its shore a ruled line 1.80 times the bar
  `StraightRunTest`'s `no shore is a ruled line` derives. Nothing about the *bearing* fixes it:
  routing that pass by `FlowRouting`'s `byBestTwo` rule leaves the run at exactly 75 cells in
  exactly the same place, because the reach lies inside the drowned basin's own fill flat where the
  staircase admits too few eligible neighbours to draw between. The retreat is meant to be
  geometric — `MAX_POST_CUT_OUTLET_PASSES` records 0.60, 0.34, 0.22 ... of the field per pass on
  718106 — and a knickpoint that consumes its whole sill on the first pass is not a knickpoint.
  Whoever opens it should say what bounds one pass's bite, with the figure derived rather than
  chosen, and should look again at whether a cut one cell wide belongs in the sea mask at all:
  `RiverStage.openWater` and `DrownedValleys` both hold that a strip of water one cell wide is a
  channel and not a body of water, and the sea mask has no such rule. `StraightRunTest`'s
  `report how straight every shore is` is the instrument, and prints the figure every run.
  2026-09-14, F30.
- **Closed 2026-09-20 by F30b.** *The ruled course over a filled basin is still there, and buying it costs Earth figures.* Neither of the two fixes F30 measured is what landed: the flats keep their staircase on the filled field, and the routing alone reads a potential laid across each flat, so no level, lake or outlet walk moved and no Earth-derived guard was paid. `FlatRouting` and the F30b row carry the figures: 76 to 44 ruled runs over raised ground on 718106 at 2048. What follows is the entry as it stood. Also
  measured at 00b13fe, before S2b; the flats and their staircase are exactly as they were, so the
  mechanism stands even though the two bodies it was measured on have gone. F30
  measured what it takes to stop the depression fill's flats routing water dead straight everywhere,
  rather than in the one pass that turns such a path into open water. The fill raises each cell of a
  flat one `FlowRouting.FLAT_GRADIENT_STEP` above the cell the priority flood reached it from, so
  the routing surface inside a flat is the flood's own expansion order, its contours are the grid's
  metric exactly, and neither Tarboton's facets nor Rho8's draw has anything to work against.
  Routing every flat by the bed instead, with the draw, fixes it — 364673 at 2048 falls from 1.75
  times the shore bar to 0.46 — and takes three Earth-derived guards with it: seed 59758 at 1024
  keeps a lake of 1.83 times the Caspian's share of its land against the 1.4 times
  `OutletResolutionTest` allows, `RiverWidthTest`'s drawn pen goes to 2.46 px against the 1.23 the
  nib declares, and `OutletIncisionTest`'s control loses the separation it exists to show. Narrowing
  it to `SeaLevelStage.drainDrownedBasins` alone — the one pass whose cut becomes open water — does
  take the 41-cell canal in the author's own window away, and costs one Earth-derived guard instead
  of three: seed 1234 keeps 189 cells of water the ocean cannot reach, against `SeaLevelHistoryTest`'s
  rule that every pocket no larger than the Caspian is gone. Ground rule 5 forbids paying an Earth
  figure for a measurement, so both were reverted and what shipped is the measurement. Whoever opens
  this should start from the narrow one, which is a hundred lines and one guard away, and find out
  why that pocket survives the enclosure rule's second pass. It is F15's and F18's own family.
  2026-09-14, F30.
- **Closed 2026-09-20 by W3.** *One glacial basin's floor sat exactly on Salar de Uyuni's
  flatness.* 364673's great southern basin had been on that bar for as long as the bar existed and
  went over it when I1 gave the ice a margin that tapers: 30.7% of its floor within a metre of one
  height over 905 m of relief against 27.4% allowed, 1.12 times the bar. The mechanism was the
  flexure and not the carving - a basin is cut into rock before the ice is weighed, and what the
  load then does to it is *tilt* it, so a thinner margin presses its bed down less, the tilt is
  weaker and the floor reads flatter. W3's moisture budget moved the rain that decides where the
  ice is at all, and the basin came back inside with room to spare; the worst floor over every
  audited seed is now seed 7's 45-cell basin at 13.3% against 100% allowed, 0.13 times the bar. The
  exemption, the clause that kept it measured and the clause that kept it to one basin are all
  gone, and `GlacialBasinShapeTest` asserts the floor claim over every basin on every seed again.
  **The question the entry raised is still open and is not closed by this**: whether a basin ought
  to be cut *after* the load rather than before it. The order is the real question, it is older
  than I1, and nothing here has answered it - what has changed is that no measurement is currently
  pressing on it. 2026-09-14, I1; closed 2026-09-20, W3.
- **The sheet's scour is not lineated, though its flow is radial.** I1 gave the sheet a surface
  and a flow down it, and the flow is the dome's: 70-92% of the ice within 500 km of the summit
  flows outward, at a mean 35-66 degrees off radial, against the 50% and 90 degrees a bearing that
  has never heard of the dome gives. What has *not* followed is the scour. The hummocky lowering is
  averaged along each cell's own flow line for six cells, which should stretch the features along
  the flow and leave the field's gradient standing across it - and the gradient measures |cos| 0.74
  to 0.79 against the flow on the four standard worlds at 512, *above* the 0.637 an isotropic field
  gives, so if anything it is aligned with the flow rather than across it. Two candidate causes, and
  neither is settled: a converging flow makes neighbouring lines share most of their samples a few
  steps down, so the field varies as slowly across the flow as along it; and much of what gradient
  is left belongs to the edge of the mask and to the `min` against the already-carved ground, which
  have no bearing of their own. Whoever opens it should measure the lowering field's structure
  tensor rather than its plain gradient, and should look at sampling the noise in a frame stretched
  along the flow instead of averaging along it - the reason I1 did not is the east-west seam, which
  a rotated periodic noise does not close. `IceSheetTest` prints the figure beside the isotropic
  control and asserts only the radial half. 2026-09-19, I1.
- **An outlet trough asks for a fjord and gets half of one.** I1's outlets cut in proportion to the
  ice they are delivering, and on 718106 at 512 the deepest asks for 2,051 m, which is between
  Sognefjord's 1,308 and Skelton Inlet's 1,933. What lands on the ground is 1,025 m, half of it, and
  two of this stage's own rules take the difference: the cross-section only planes ground it is
  actually under (`GlaciationStage.cutShare`'s burial term), and nothing is ever cut below the
  waterline, because moving one cell of the sea-level percentile moves every other. Both are right
  to, and the second is the one K4 exists to lift - a fjord is a trough the sea has *drowned*, and
  until the sea can reach it the trough has to stop at the shoreline. The note is here so that K4
  reads the figure rather than rediscovering it. Two of the four standard worlds grow no outlet at
  all, which is the 2% `GlaciationConfig.outletCatchment` bar doing its job on a sheet whose flow
  does not converge anywhere; whether that bar is right wants measuring on more than four worlds.
  2026-09-19, I1.
- **A trough is still stamped along a D8 path, and at 2048 you can just see it.** I2 stopped the
  cross-section planing ground that stands above the ice, which is what made the slab, but the
  cross-section is still laid one cell at a time along the flow path and a flow path still runs
  dead straight at one of eight bearings. What is left on 364673 at 2048, in the crop at
  `desktop/build/i2-crops/after/364673-2048-window.png`, is a faint pale smear along the two legs of
  the reach and a faint brightening where they cross — the same cross, at tens of metres instead of
  the 1,130 to 1,370 m the planing was worth. It reads as a valley rather than as a stamp and no
  guard fires on it, so it is a note rather than a defect; whoever picks it up should look at
  smoothing the stamped axis rather than at the cross-section, since the cross-section is now
  bounded by the ground. 2026-09-14, I2. **Not what I3 was:** the vertical ruling reported on seed
  878210's ice was the sheet's surface and not a trough at all — that world carries one outlet of
  seventeen cells and none after the mask was floored — so this entry is still open and still
  wants a render at 2048 of a reach with two legs. 2026-09-21, I3.
- **`cutBasins` cuts one basin a world, or none, and the sinuosity test is why.** Tallies at 1024 on
  the four seeds I2 measured: seed 42 one basin from ten candidate stretches, seed 7 one from
  twelve, 718106 one from nine — and 364673 at 2048 **none at all**, from no candidates. Every
  refusal is `GlaciationConfig.minSinuosity`, which asks the whole stretch of ice inside one reach to
  have walked 1.25 times the straight line from its head to its lip. A reach is at most
  `basinSpacingKm` long or one `basinDropMetres` of descent, whichever ends first, and over that
  short a run of a D8 path 1.25 is a hard test to pass. The consequence is that the valley regime's
  over-deepened basins — the landform this stage's own KDoc calls the thing that makes lakes — are
  almost never cut, and nearly all the standing water the ice leaves is the sheet's scour. Whether
  the bar is wrong or the reaches are too short to wander in is not settled, and it wants measuring
  before either is moved. 2026-09-14, I2.
- **The straight rivers and ruled lake shores on 364673 are not the ice at all.** The author
  reported three things in the window at (1560,1480)-(2048,1968) and only one of them was glacial.
  The lakes at about (1740,1760) and (1715,1825), whose shores run straight at 45 degrees, and the
  dead-straight north-south river at x = 1788 between y = 1717 and 1770, are *identical* with
  `GlaciationConfig.enabled` false: zero cells of water differ in a 61-cell box around either lake
  and every flow target along that river is the same with the ice off. So whatever rules those
  shores is upstream of this stage — the terrain the belt is built from, the depression fill, or the
  routing — and it is still there. The straight ridge the upper lake's north-east shore lies against
  is the thing to look at first. 2026-09-14, I2.
- **A continent has no slope of its own, and the drainage shows it.** Since S2's second pass the
  base relief is shaped into a band around 400 km, which is where Earth's non-orogenic continental
  topography sits and where the eye reads a range — and it left the ground with almost nothing at
  the wavelength that makes a *long river*. The Mississippi, the Ob, the Parana and the Congo are
  long because the ground tilts one way for two thousand kilometres, and this world's continental
  crust is one thickness everywhere, so between its belts it is level.
  `TerrainConfig.regionalReliefShare` puts some of the map-scale component back, and S2's third pass
  raised it from a tenth to a sixth after finding that a tenth cost far more than the bifurcation
  ratio the second pass measured it by: at a tenth, lakes covered 3.55% of the land against Earth's
  1.48% at this cell area and whole regions drowned into mazes of inlets, because ground with no
  long slope ponds the water where it falls. A sixth is where the drainage density lands on the
  pre-S2 generator's 0.0026 km/km² and every seed's coastline still clears Mandelbrot's floor;
  above it the coast goes and the density overshoots. What a sixth buys is bought against the
  coast, and the trade is the finding: `main` before S2 had both — a coastline of 1.17 pooled *and*
  Earth's drainage — because its shoreline was a percentile through a fractal noise field rather
  than a contour across a 4,500 m crustal step. Every other lever was measured and none of them moved it: the corner
  wavelength over seven values, the relief's amplitude over 700 to 2,000 m (with the submerged
  share moved with it to keep the cut on the datum), the amplitude on orogens, the margin's own
  roughness over 0.35, 0.70 and 1.00 — worth 0.01 on the dimension, because the window that lets a
  margin wander is zero where the shoreline actually stands — the fine detail noise, the
  enclosed-sea rule, and a continental interior swell of Bond's own amplitude and wavelength built
  for the purpose and then removed because the metrics could not see it. What is wanted is not a
  swell of the surface but a variation in the crust's own thickness, which is the same thing the
  epicontinental-seas entry below wants. 2026-09-13, S2.
- ~~**There are three times as many lakes as there were, and they are the right area.**~~ Answered
  at S2's fourth pass, by the crust rather than by anything the entry proposed: giving the
  continental crust a thickness that rises inland gave a continent a slope of its own, and the
  water that had been standing on it runs. The lake share of land is 0.70% against Earth's 1.48% at
  this cell area, where the third pass measured 1.73% and the pre-S2 generator 0.54%. What the
  entry said below is kept because the question it asks — which of the count and the area is the
  defect — is still unanswered, and is now asked of a generator with too *few* lakes rather than too
  many. The original reading follows.

  Measured over the five standard worlds at 512 after S2's third pass: 1.73% of land under lakes
  against Earth's 1.48% at this cell area and the pre-S2 generator's 0.54%, in 39 lakes against its
  13. So the map
  now holds about Earth's share of its land in lakes where it used to hold half of it, and it does
  that with twice as many, each smaller. Which of the two figures is the defect is not settled:
  Earth's lake *count* at a 275 km² floor is not a number this project has looked up, and the
  Pareto exponent M1 does assert is 1.05 against Downing's 1.06. Whoever looks should start by
  asking where the extra basins are — they are not the ice moat and they are not the bend the plate
  makes at the end of a round, both of which S2's third pass fixed and which were worth about a
  third of them between them. 2026-09-13, S2.
- **The rivers deepen their notches by a fifth where they used to deepen them by half.** Measured
  along the same courses on the same world's un-eroded ground, seeds 7, 42 and 1234 at 512: the
  tree before S2 cut its channels to 0.0148 of the height field out of ground standing at 0.0075,
  and this one cuts to 0.0186 out of ground standing at 0.0157. The finished channel is a quarter
  deeper and the *deepening* is less than half what it was, because the ground the rivers are
  handed is twice as rough at this cross-section — the base relief is a band at 400 km with an
  amplitude in metres where it used to be a `1/k` surface renormalised to its own extremes. Whether
  a stream-power law calibrated on the smoother ground is under-cutting on the rougher is S3's
  question, and it is the same question as whether `K` should vary with the rock (H3).
  2026-09-13, S2.
- **The thermal sweeps no longer give a mountain its flanks.** S2's third pass raised the critical
  slope from 12 m/km to 60, which is the gentlest of Earth's great mountain fronts read over a
  cell's width, and every measurement improved — the belt flank stopped being planed into an
  annulus, the coastline rose, the lakes fell. But the figures are flat from about 36 m/km upward,
  which says the sweeps now reach almost nothing a belt profile draws, and `GEOGRAPHY.md` still
  says they are what gives a mountain its flanks. They are not; the rivers are. Either the claim
  should go or the sweeps should be given a threshold that means something at a 23 km cell, which
  is a question about what a sub-cell distribution of slopes does and belongs with lithology (H3)
  rather than with a constant. 2026-09-13, S2.
- ~~**The spreading rate this world needs is faster than Earth's fastest ridge.**~~ Closed by TH1-1,
  2026-10-20: the floor is the tectonic history's, made at ridges that spread at the plates' own
  relative motion, and the standard seeds' present ridges spread at a mean half rate of 27 to 59
  km per Myr (`TectonicHistoryTest`), Earth's ridges between. The entry as it stood: Sea floor is
  destroyed as fast as it is made, so the mean age of a planet's floor is its ocean's area over its
  ridges' production, and a world with less ridge for its ocean has to spread faster or its floor
  would be older than the planet. `PlateStage.seafloorAgeOf` therefore solves the rate from Earth's
  mean ocean depth rather than declaring it, and the figure it reaches runs to a few hundred kilometres per million years against
  Earth's area-weighted mean of 28 mm/yr and its fastest, the East Pacific Rise, at 75. The cause is
  the plate partition: fourteen Voronoi plates on a cylinder put most of their boundaries between
  crusts that are not both oceanic, so this map carries about half Earth's ridge length for its
  ocean area. Giving the plates a spreading history — ridges that propagate, and triple junctions
  that migrate — is what would fix it, and it is a chunk rather than a knob. 2026-09-13, S2.
- ~~**The deep sea floor is some 600 m shallower than Earth's, and the missing 600 m is the margin.**~~
  Closed by TH1-1, 2026-10-20: `IsostasyConfig.oceanicMeanFloorMetres` is retired and the floor
  stands at its own age's depth, the history's; floor 5 to 6 km deep is 0.13 to 0.23 of the sea on
  the standard seeds at 512 rows against Earth's 0.21 (`ContinentsInsidePlatesTest`). The entry as
  it stood:
  Earth's mean ocean depth of 3,682 m is a mean over the whole ocean, and about a fifth of that
  ocean is shelf, slope and rise standing on continental crust; the deep floor away from the margins
  averages nearer 4,300. `IsostasyConfig.oceanicMeanFloorMetres` anchors this generator's *oceanic
  crust* at 3,682 rather than at 4,300, which keeps the whole ocean's mean where Earth's is at the
  cost of the deep floor's, because the model has far less of that shallow fifth than Earth does.
  Which of the two to anchor on is a real question and it is the same question as the
  epicontinental seas below: drown the continents as much as Earth drowns its own and the two
  figures reconcile. 2026-09-13, S2.

- **The coastline is drawn by the cell-scale relief on low ground, and this pass took some of that
  away.** The box-counting dimension is a measure of how crinkled the shoreline is at four, eight
  and sixteen cells, and what crinkles a contour at that scale is the height noise around it
  divided by the slope it crosses. S2's fourth pass made the texture proportional to the local
  relief, which is smallest exactly where the shoreline is, and the pooled dimension came down from
  1.149 over five seeds to 1.129 over four — still inside Mandelbrot's 1.25 ± 0.15, but seed 99 at
  1.092 is under its floor on its own, which is why `EarthLikeness`'s clause is now asserted pooled.
  The same trade is the first entry in this file read the other way round: `main` before S2 had a
  coastline of 1.17 *and* Earth's drainage because its shoreline was a percentile through a fractal
  noise field, and every rule that has since given the ground a physical shape has cost the coast
  something. What would buy it back honestly is a coastal *process* — waves, longshore drift, a
  barrier island — which is section 5 of `REALISM_AUDIT.md` and is nobody's chunk yet.
  2026-09-13, S2.
- **A sixth of the map-scale relief may no longer be needed, and nothing has measured it since
  the crust got a slope.** `TerrainConfig.regionalReliefShare` was raised from a tenth to a sixth
  at S2's third pass because at a tenth the water ponded: lakes covered 3.55% of the land and whole
  regions drowned into mazes of inlets. S2's fourth pass gave the continental crust a thickness
  that rises inland, which is a long slope of the same kind and a better-founded one, and at a
  tenth *and* a flat crust the lakes now read 0.96%. So the control `GroundTextureTest` used no
  longer bites and the sixth is carrying an unknown share of its own weight. What it costs is
  measured: TODO's first entry records that a sixth is bought against the coastline. Somebody
  should sweep the share again on the new ground and take back whatever the crust is now paying
  for. 2026-09-13, S2. *S2b, 2026-09-14: the control has now been taken out of
  `GroundTextureTest` rather than printed, and re-measured on the repaired ground it reads 0.84% of
  land in lakes against a bar of 2.22% — it passes by a factor of two and a half. The clause it
  stood in no longer claims to justify the sixth, so this entry is the only thing holding the
  question.*
- ~~**Two `JumpFloodDistance` callers still measure north-south distance with the cell's width.**~~
  Closed on every grid the application makes by the switch to square cells, 2026-09-29, Q6: since Q5 every size is a grid twice as many cells across as down, so a row and a column are the same length on the ground and the cell's width is its height: the glaciation's two distances are
  kilometers both ways. A test's grid of cells twice as wide as tall still has it. As it stood:
  S2b gave the flood a row scale and passed it from `PlateStage`'s craton reach and sea-floor age,
  and Fix 2 from `ClimateStage.waterDistance`, `SeaLevelStage`'s distance to land and
  `PlateStage.boundaryDistance`, with a guard apiece. What still counts cells and converts with
  `cellWidthKm`, so reaching half as far north-south as the kilometres it is given, is
  `GlaciationStage`'s distance to the ice edge and distance to ice, which belong with the ice's own
  redesign. 2026-09-14, S2b; 2026-09-24, Fix 2.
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
- **Closed 2026-09-29 by L1.** *No seed left in the rift scan floods as three separate gulfs, so that bar is withdrawn.* With Earth's half-grabens (60 to 160 km, sills 50 km across) the scan over seeds 1 to 40 finds seeds 33 and 35 flooding as three and four bodies of sea against the control's one, and the clause is armed again on seed 35 (`RiftSegmentationTest`, docs/DESIGN_LEDGER.md, L1). What follows is the entry as it stood.
  `RiftSegmentationTest` held three figures against the unsegmented control: separate bodies of sea
  inside the rift, land bridges crossing it, and how much the flooded width varies along its length.
  On the ground S2b leaves, the same twelve-seed scan the class documents finds no seed that clears
  three bodies with a control that fails — seed 77 reads three either way, and every other segmented
  rift floods as one body or two. The other two bars still separate the two worlds widely (seed 43
  reads 3 bridges and 0.15 of variation against 0 and 0.04), so the clause keeps its teeth, but the
  claim that a flooded rift is a *chain of basins* is now only carried by the picture. What would
  restore it is a rift that subsides below the waterline along part of its length and not the whole
  of it, which is the rift's own subsidence entry above; today a rift either floods end to end or
  stays dry, and the accommodation zones show as bridges rather than as sills between gulfs.
  2026-09-14, S2b.
- **`outletFallToTheWater` has one seed's worth of guard left, and it wants a synthetic sill.**
  The rule is that the outlet notch measures its channel's fall to the water it empties into rather
  than to the last cell of land, so a sill lying level to the shore is not read as having no
  gradient at all. `OutletIncisionTest` shows it by generating two worlds per seed and comparing
  their largest drowned basin, and S2b's depression fill has taken most of that difference away:
  the flood now raises land standing below the water beside it, which is the ground such a sill is
  made of, so the fill does part of what the outlet walk used to be left to do. Over the case's six
  seeds, without the step against with it, 718106 reads 0.1397% of land against 0.1319% and is the
  only one that still shrinks; 99 reads 0.1093% against 0.1095%, 7 nothing against nothing, and 42,
  1234 and 43 read *larger* with the step because cutting a level sill lets a neighbouring hollow
  join the sea and a different body becomes the largest drowned one. A guard resting on one seed's
  6% is a guard waiting to go green for the wrong reason. What it wants is a synthetic basin with a
  sill level to the water, the way S2b's other three guards are built. 2026-09-14, S2b.
- **The drainage density has no Earth figure, only a regression bar.** `GroundTextureTest` holds
  the channel length per unit area within a third of what the pre-S2 tree measured, which is a bar
  against a generator and not against a planet. It was a fifth until this pass and moved because
  the ground now drains — the lake share fell from 1.73% of land to 0.70% against Earth's 1.48%
  while the density rose from 0.00256 to 0.0032 km/km², which are the same fact twice. What is
  missing is Earth's own channel length per unit area *at this instrument's support threshold* of
  275 km², which M1 never looked up because its own drainage row is a shape claim (density peaks
  on the dry side of the aridity index) and not a level. Until somebody does, the direction of a
  change in this figure cannot be read. 2026-09-13, S2.
- **A glacial trough has no bounded reach.** `GlaciationConfig.runOutKm` is 187.5 km and says how
  far a trough may continue past the frozen mask onto ground an ice age's ablation would keep warm.
  The trunk pass does not read it: it follows a flow path down from a cirque for as far as the path
  descends, so a trough off a six-kilometre massif ends four kilometres warmer than its head and
  three hundred kilometres away. `SnowBalanceTest`'s carving control had to gain a floor in cells
  because of it — the warm tail is a fixed cost per trough and its *share* of the carved ground
  grows as the ice shrinks, which is how a seed with 0.9% of its land under ice reads 10% of its
  carved ground above freezing where a seed with 8.7% reads 0.5%. Either the trunk should stop at
  the reach the setting names or the setting should be retired as a description of the cirque pass
  alone. 2026-09-13, S2.
- **The lowest ground on the map is the roughest, and on Earth it is the flattest.** Since S2's
  fourth pass the base relief's texture follows the local relief, and the relief itself follows the
  crust: `TectonicsConfig.marginReliefStandardDeviationMetres` at the crust's own edge falling to
  `cratonReliefStandardDeviationMetres` inland. What that leaves is a coastal band carrying the
  margin's 700 m of spread, so on four of the five standard worlds at 512 the *lowest* quarter of
  the land is rougher than the second quarter — 69/47, 91/66, 44/37, 44/41 and 66/35 m of
  cell-scale departure — where `main`'s rises monotonically with elevation on all five. Earth's
  coastal plains are the flattest large ground there is (the Gulf, the Atlantic, the Amazon, the
  Ganges, the West Siberian), and they are flat because they are built by deposition rather than
  left by erosion. The margin's figure is doing two jobs at once — the structure of the shelf and
  the texture of the plain behind it — and only the first of them is what it was derived for. What
  is wanted is the coastal plain as a depositional apron, which is the deposition stage's business
  rather than the noise's. 2026-09-13, S2.
- **The continental crust's altitude spreads by a fifth more than Earth's.** With the field on an
  absolute ruler the spread can be read directly: over the five standard worlds at 512 the standard
  deviation of altitude over cells that are more than half continental crust is 1,341 m. Earth's,
  worked from its own hypsometry — 71% land at a mean of 840 m and a spread near 1,090, 29% drowned
  at a mean near −400 and a spread near 500 — is about 1,110. The excess is the same one the entry
  below names as too much high ground, and it is now a single number that a guard could hold if
  anybody decided which of the model's amplitudes should give: the margin's relief, the belts'
  along-strike swell, or the gravitational limit. 2026-09-13, S2.
- **This generator's continents have no epicontinental seas.** Earth's continental crust covers
  41.2% of the surface and its land 29.2%, so 29% of the continents are under water; this generator
  drowns a fifth of its own, which is what `TectonicsConfig.continentalCrustSubmergedShare` carries
  and what its sea-level cut is solved against. S2's second pass closed most of the gap by giving
  the continental surface Earth's own spread about its mean — 700 m of standard deviation, where
  the first pass gave it a fifth of that — and the shoreline residual came down from 428-796 m to
  -187 to +112 m. What is left is the harder half and it is nameable: there is no Hudson Bay, no
  Baltic, no North Sea, no Sunda shelf, because nothing in the model floods a continent's *interior*.
  That is a question about how the crust's own thickness varies inside a plate, which the model does
  not represent — every continental column is 41 km of crust. A swell of the surface at Bond's
  amplitude and wavelength was built for S2's second pass and measured: it is not the same thing and
  the metrics could not see it, so it was removed again. What is wanted is thickness.

  S2's fourth pass gave the crust a thickness that varies *with distance in from its own edge* —
  44.6 km in the craton against 32.6 at the rim — and that is what moved the drowning to the
  margins, from 68% of it within 500 km of the crust's edge to 81%. It is not what this entry
  wants. A Hudson Bay is thin crust in the *middle* of a craton, which is a failed rift or an old
  suture and not a distance from anywhere; the profile this pass added cannot draw one, and the
  drowned share fell from a fifth toward the rim rather than rising toward Earth's three tenths.
  What is wanted is still thickness, and now specifically thickness that varies with the crust's
  own history rather than with its geometry. 2026-09-13, S2.
- **There is half again too much high ground.** With the field on an absolute ruler the land's
  elevation distribution can be read against Earth's for the first time, and the top of it is fat:
  over the five standard worlds at 512, 4.0-13.0% of land stands above 3 km against Earth's 5% and
  3.2-7.6% above 4 km against Earth's 2%, while the bands below 2 km are close (25.8-79.3% above
  1 km against 31%, the spread being how far each seed's sea-level cut sits from the datum). Two
  candidates and neither was measured apart at S2. The belts' along-strike swell puts a strong
  pair's crest eight times above a typical one's, which is a much wider spread than Earth's ranges
  have; and the gravitational limit compresses everything above 3 km toward 6 km rather than
  removing it, so what the limit refuses to raise it piles up instead. Lowering
  `TectonicsConfig.beltReliefMetres` from 13,000 to 10,000 moved the figures by less than a tenth,
  which says it is the limit and the swell rather than the scale. 2026-09-13, S2.
- **A rift trough does not subside while it opens.** S2's uplift field is positive only: it takes
  the part of a belt's stamped profile that stands *up*, so a rift's shoulders rise every round and
  its floor does nothing. On Earth the floor is the half that moves — a half-graben subsides as its
  master fault slips, which is why the Gulf of California and the Red Sea are drowned across their
  whole width and this generator's coastal rifts show a dry hinge shelf. The mechanism is one sign:
  give `CONTINENTAL_RIFT` a negative rate on the trough as well as a positive one on the shoulders,
  scaled by how far the rift has opened. It was left out of S2 deliberately, because the E-track's
  rift lakes are held to `RiftDepthTest`'s and `OutletIncisionTest`'s bars and deepening a trough
  round by round is exactly what E7 measured and refused when it was done by the stamp. Whoever
  takes it should read E7 and E8's notes below first. 2026-09-13, S2.
- ~~**An old belt's rounding is not the same spread in kilometers at every grid.**~~ Retired by
  TH1-1, 2026-10-20: no past belt is stamped or rounded any more; an old belt is the thickening the
  history left in the crust, read on its lattice and drawn the same at every grid. The entry as it
  stood:
  `PlateStage.roundWithAge` rounds a past epoch's uplift by a Gaussian of spread
  `sqrt(2 r (r + 1) / 3)` cell widths, with `r` the setting `TectonicsConfig.beltAgeBlurKm` read in
  cell widths: the spread two box passes of that radius had. The formula is not proportional to
  `r`, so the same 70 km radius spreads 0.94 of itself at 23.4 km cells and 0.85 at 5.9 km cells
  (2.83 and 10.2 cell widths of spread for 3 and 12 cell widths of radius at one epoch). The
  physical statement is a spread in kilometers, `sqrt(2/3)` of the radius, which is what the
  formula tends to on a fine grid; Q2 kept the formula because restating it would move every world
  at every grid, and a chunk that changes the tectonics should take it. 2026-09-28, Q2.

- **Reopened 2026-10-08 at C1b**, whose rain moved the ground: four sea cells of the export's world come back over its shoreline (`DataExportTest`, a C1b known failure), the cause still untraced. **Closed again 2026-10-08 at K2**, whose worlds have no sea cell over its shoreline; the clause is armed, and the cause of the cell L1's worlds had was never traced. **Reopened 2026-10-03 at L1's review round.** L1's first rifts moved seed 42's ground and took the cell with it, and the clause was armed (closed 2026-09-29); with the rift valleys at Earth's width one sea cell of seed 42 at 512 rows stands over its shoreline again, where is not located, and `DataExportTest`'s clause is recorded again as a known failure. The cause is still not traced. *One sea cell of seed 42 at 512 rows stands above the shoreline the sea stage cut.* At column 33,
  row 414, beside the land, 9.0e-5 of the field (about half a meter) over the line; the same seed on
  the 512 by 512 grid has none. `DataExportTest`'s open-sea clause, which the heightmap draws
  faithfully, runs as a known failure on it. Which of the sea stage's rules leaves water over the
  cut (the drowned valleys, the littoral grading, the enclosed-sea repair) is not traced.
  2026-09-28, Q4.
- **A lake's area still follows the cell count after L1, and a lake still floods the one-cell
  gullies around it.** Q4's entry, updated by L1 (docs/DESIGN_LEDGER.md, L1). What L1 found and
  fixed: the rifts' half-grabens were drawn from a stream seeded by a cell index, so a rift was a
  different chain at every grid, and seed 42's trough held a closed basin of 2,455,444 km2 of
  catchment and a lake of 281,662 km2 at 512 rows alone; and a closed basin's water stood at one
  level over the lowest cells of the whole basin, so its separate hollows were drawn as one lake
  (seed 42's lake 1 at 512 rows was eight pieces). Both are fixed: a rift is the same rift at every
  grid (`RiftIdentityTest`), and each hollow is its own lake (`LakePockets`, `LakeBodyTest`).
  What remains, measured on `ScaleFreeTest`'s four seeds as a seed's lake share of land and its
  largest lake across 256, 512 and 1,024 rows (the tree before L1 in brackets): seed 7 x1.96 and
  x5.38 (x1.28 and x1.67), seed 42 x1.49 and x1.46 (x2.87 and x4.73), seed 1234 x2.10 and x1.50
  (x1.79 and x2.83), seed 99 x1.59 and x3.48 (x3.21 and x8.08), against a provisional bar of 1.35
  run as a known failure. Re-taken at L1's review round, whose joins are relay ramps: x1.36 and
  x2.30, x1.56 and x2.58, x1.80 and x3.44, x4.53 and x13.52: seed 99's largest lake 254,883 km2 at
  256 rows and 18,848 at 1,024, a drowned trough basin held as land that the post-cut outlet
  drained at one grid and not the other. With the valleys at Earth's width the basin is not made
  and the spreads read x1.66 and x2.47, x1.23 and x1.31, x2.21 and x2.56, x1.26 and x1.38; with the
  outlet off seed 99's largest lake is 488,342, 274,246 and 291,069 km2 at 256, 512 and 1,024 rows,
  which is L2's to take (docs/DESIGN_LEDGER.md, L1). On the five seeds of L1's diagnosis the whole lake area reads, at 256,
  512 and 1,024 rows and on the 512 by 512 grid: 42 310,913 / 330,963 / 464,172 / 321,625 km2; 7
  340,027 / 229,202 / 173,653 / 213,135; 99 445,496 / 280,014 / 410,751 / 310,913; 718106
  134,583 / 178,116 / 199,677 / 162,048; 59758 244,446 / 330,276 / 343,117 / 409,515. Three
  causes are left, each measured and none fixed here:
  - **The post-cut outlet** (L2, next): it cuts 1.35 m a pass and is still cutting at its sixteen
    passes, so a drowned basin's size is the pass count's. Seed 99's largest lake, 329,556 km2 at
    1,024 rows against 94,757 at 512, is a basin whose floor stands 130 m below the sea.
  - **Whether a rift trough is sea or land follows its sills.** With Earth's half-grabens the
    trough is a chain of basins joined by sills 50 km across; on seed 42 the chain is one body of
    enclosed water over the enclosed sea's cap (`SeaConfig.enclosedSeaMaxShareOfSurface`) at 256 and 512 rows, so it stays sea, and at
    1,024 rows the sills part it into basins under the cap, which become land and hold a chain of
    lakes, closed but for one (the world's closed water is 124,420 km2 there against 38,315 at 512
    rows). Earth's rift chains are lakes where the
    sea cannot reach them, which is the 1,024-row answer; the sea stage's enclosure rule and the
    post-cut outlet between them decide it at each grid, which is L2's ground.
  - **Chaos.** Re-drawing the routing's per-cell sub-grid draw (`FlowRouting.subGridDraw`'s salt)
    at 512 rows moves the five seeds' lake area by -11%, +4%, -25%, +19% and -22% and the largest
    lake by up to 44%; re-drawing the delta lobes' per-cell wobble (`HydraulicErosion.wobble`)
    moves it by +23%, -10%, +1%, -2% and -7%, seed 42's largest lake doubling. Both draws are per
    cell by design, standing for relief finer than a cell, so there is no key that makes them the
    same draw at another grid; what they show is that a lake census cannot hold tighter than about
    a quarter between any two runs that route differently, which is the floor any bar on it sits on.
  The gullies are unchanged: the comb (`CombGuardTest`'s `SYMMETRIC_COMB`) still stands one-cell
  gullies under the lakes' shores. Recorded without a bar in `ScaleFreeTest`, since no fractal
  dimension for lake shores has been sourced independently: the lakes' shore per km2 of lake grows
  from 0.073 to 0.156 to 0.269 km on seed 7 across 256, 512 and 1,024 rows, an outline dimension of
  1.53 and 1.39 read as 1 + log2 of the growth, and 1.28 to 1.92 on the other seeds, where natural
  coasts run 1.2 to 1.3. No claim of resolution independence is made for lakes until L2 lands.
  2026-09-28, Q4; 2026-09-29, L1.
- ~~**Whether a plate is continental can change at 256 rows.**~~ Retired by TH1-1, 2026-10-20: the
  crust is the history's, made on its own lattice in kilometers, and the map only reads it, so a
  world's continents and plates are the same at every grid. The entry as it stood: The crusts are handed out by
  accumulated cell counts against a target share and by raster adjacency between plates
  (`PlateStage.drawPlates`), and a plate near the target's edge, or two plates touching along a
  cell or two, can come out differently on a coarse grid: over seeds 1 to 60, the crusts differ
  between 256 rows and 512 or 1,024 on two seeds (seed 2's plate 10 is oceanic at 256 rows and
  continental above; seed 54's plates 0 and 1 swap), and 512 and 1,024 rows agree on every seed.
  The rift pairs differ on five, three of them a short rift 256 rows does not resolve (seeds 1, 22
  and 40). None of the five seeds L1 measured is affected, so it is not a cause of their lake
  spread, and it was left alone. What would settle it is the crusts chosen by area on the ground
  and adjacency by a length of shared boundary in kilometers. 2026-09-29, L1.
- **The rifts may be too long and too common, and the sill guard cannot see a rung at Earth's
  width.** Measured at 512 rows once the valleys were narrowed to Earth's 55 km: the standard seeds
  carry 53 to 242 km of continental rift axis per million km2 of land, 134 on the mean, against
  Earth's 85 (64 without the West Antarctic system); seed 1234 carries 6,640 km in two systems.
  Reported, not asserted: what sets how many continental pairs pull apart is the plates' drift and
  classification, not the rift's profile. Of the dry axis, 0 to 43% drains down the valley to the
  sea for 160 km or more, the rest to closed basins or across the flank; both are Earth's and
  neither is steered. `RiftSillGeometryTest` passes the relay ramps and would pass the rungs too at
  this width (a join square to a 4.7-cell valley is too short a line for the census), so it guards
  the valley and its shoulders and no longer the rungs; and the shoulders still switch at each join
  square to the rift over their 105 km, faintly on the plate floor. 2026-09-30, L1's review round.
- **At 256 rows a rift's anchor can sit two cells off.** `anchoredCourse` anchors a course at the
  first cell whose bisector coordinate reaches zero; on seed 59758's rifts 1-13 and 3-10 the 256-row
  course reads 54 and 41 km further along than the 1,024-row one at the same ground (the median over
  cells matched within a cell), where every rift at 512 rows is within 17 km. `RiftIdentityTest`'s
  share passes, leaving each stretch's end half-grabens out as its text allows. What would settle it
  is an anchor fitted over the course rather than read at one crossing. 2026-09-30, L1's review
  round.
- **Seed 5's ocean does not solve with the pressure departure off.** `OceanCirculation` stops at a
  relative residual of 0.0017 to 0.0019 after its 200 iterations against a tolerance of 0.001, at 256
  and 512 rows, with `climate.pressureWinds` false (the setting `MeridionalWindTest` builds its
  worlds with), and solves with it on; the tree before L1 fails the same way, so L1 did not cause it.
  Found by L1's monsoon scan, which skipped the seed. 2026-09-29, L1.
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
- **The shared worlds drop a class's own variants before a plain world nobody will ask for again.**
  `WorldLender.admit` makes room by dropping the least recently lent variant first, then a plain
  world only one class has asked for. A class that borrows the four standard worlds and a variant
  of each, as `PressureWindTest` does in each of its tests, therefore drops its own variants to
  admit the next one while a plain world another class finished with stays, and on square cells,
  whose worlds hold 78 MB of arrays each against the 700 MB `SharedWorlds` keeps, it makes its four
  variants three times over: eight extra generations, about 160 s of the tier. Raising the
  retention is not the way: at 1.25 GB a worker ran out of its 3.5 GB heap. Preferring to drop what
  the class now borrowing has not asked for is the candidate; `SharedWorldsGuardTest` holds the
  order as it is. 2026-09-28, Q2.
  - At Q2b `PressureWindTest` no longer does it: its variants are 20 MB at 256 rows and its
    monsoon's four at 512 are each made once. What is left is the 1,024-row worlds, 312 MB each,
    pushing the standard worlds out as they pass through: fifteen worlds made again in the worker
    that had made them, 525 s of the tier. Six were in the worker that drew `GlaciationTest`,
    where the standard seed 99 at 512 rows was made four times, and four were 1,024-row worlds
    one class had made and the next to ask found gone: seeds 42 and 7 from `GlaciationTest` for
    `ScaleFreeTest`, 7 from `GlacialBasinShapeTest` for `RibbonLandTest`, and 718106 from
    `LakeWaterBalanceTest` for `RealmIdRangeTest`. 2026-09-28, Q2b.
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


- **M1's coastline box count reads structure far below its own smallest box.** It counts the boxes
  of four, eight and sixteen cells holding both land and water, and a box is mixed by a *single*
  cell of the other kind — so a tooth one cell deep makes a four-cell box mixed and rarely makes a
  sixteen-cell box mixed, and the slope over 4 to 16 is read partly off structure under four cells.
  It is why 2.0.2 scored 1.207, inside Earth's band, with a tooth on every cell of every coast, and
  why F17 removing the teeth takes it to 1.167 pooled and 1.116 on seed 7 — inside the bar M1 asserts,
  but with a tenth of the room it had. The coast at those scales did not change: measured with a
  ruler coarsened by majority, which cannot see under its own step, the same coast reads 1.255
  pooled after against 1.260 before, and seed 7 reads 1.228 against 1.230. The repair belongs to the instrument — `CoastRoughness`'s
  `richardsonLength` is the one F17 uses and M1 could take it, or its box sizes could start above
  the scale it means to measure. 2026-09-13. Since Fix 2 its boxes are square on the ground, four,
  eight and sixteen cell widths across and twice as many rows down, and `CoastRoughness`'s with
  them: on the redrawn worlds the pooled figure reads 1.128 with them and 1.063 with boxes square in
  cells. The saturation this entry names is unchanged. 2026-09-24, Fix 2.
- **A graded coast has no barrier islands.** F17's littoral pass fills the re-entrants of Earth's
  third of the shoreline but does not throw a barrier across the mouth of one and leave a lagoon
  behind it, which is what Earth's depositional coasts are — Padre Island and the Laguna Madre, the
  Frisian chain and the Wadden Sea. A filled bay is one shoreline where a barred one is two, so the
  coast is short of both the coastline it should have and the tidal country behind it. The audit's
  K1 (wave climate and longshore drift) is the chunk that owns it. 2026-09-12.
- **The coast is still rougher at the cell than four cells up, and the rest is not channels.** After
  both of F17's passes the excess is 0.198 where 2.0.2's was 0.322, against Earth's zero —
  Richardson's plots are straight lines. Filling *every* drowned notch, estuaries and all, reaches
  the same 0.199, because what stops the fill is not the width bar but the two rules the fill is
  bounded by: new ground may not stand above the ground beside it, nor fail to fall towards the sea.
  So the residue is not the channels; it is the percentile cut running through the erosion's own
  texture at the cell, and it is still 0.288 with the lowstand switched off entirely. Closing it
  means the sub-grid correction F17 applies to drowned channels applied to the whole near-shore
  height field, which moves every coastline rather than the drowned ones and wants its own chunk and
  its own renders. 2026-09-13.
- **`OutletResolutionTest`'s resolution contract has two hundredths of room left.** Seed 59758's
  standing water spreads 1.39x across 512, 1024 and 2048 against a bar of 1.4; with F17's
  drowned-valley fill off it reads 1.37x, and the test's own comment records 1.14x when the contract
  was written, so the drift is mostly older than this chunk. A sub-grid correction necessarily does
  more at a coarse grid — that is what sub-grid means — so anything else of this kind will push the
  same figure. The term that actually misbehaves is a 755-cell drowned basin seed 59758 has at 1024
  and not at 2048, which nothing in F17 touches. 2026-09-13.
- **The littoral criterion cannot tell a coastal plain from a flat coast on hard rock.** It ranks
  the shoreline by the height of the land within 187 km and takes Earth's 31%, because no height
  derivable from Earth lands on that share: the postglacial rise calls 59% of the shoreline
  depositional and a coastal plain's own gradient calls 1.9%. The quantity in the gap is lithology —
  Finland, the Canadian Shield and western Scotland are flat, ragged and rock — which H3, a queued lithology chunk
  would supply. Until then a world's depositional share is Earth's by construction rather than by
  measurement, and a world that genuinely had less low coast than Earth would not show it.
  2026-09-12.
- ~~**A lake can be a dead-straight diagonal bar.**~~ Fixed at F18 (2026-09-13). The cause was not a
  tie among near-equal descents, as the jitter's case would have been: on the apron the trench
  crossed, the drop to the winning diagonal was 1.9489e-02 and to the runner-up 1.5050e-02, the same
  two figures to four digits at seven cells running. The plane simply faces 83% of the way from the
  cardinal toward the diagonal, and rounding a bearing to one of eight makes that 100% every time.
  `FlowRouting.flowDirections` now takes the direction from Tarboton's steepest triangular facet and
  draws the one receiver across it at the bearing's own share (Rho8), so the course follows the same
  slope without being ruled. Census of straight bars 1/0/0/0/0 before, 0/0/0/0/0 after. See
  `StraightRunTest` and `GEOGRAPHY.md`.
- ~~**A sill that runs level to the shore reads as having no gradient, so it never cuts.**~~ Fixed
  at F22 (2026-09-13). The walk that measures an outlet channel's fall stopped on the last cell of
  land, one step short of the water it empties into, so where the sill ran level to the shore the
  whole of its fall was in the step not taken and what was read instead was the 1e-6 the depression
  fill nudges a flat by. The step into the water now counts, only where the walk found no fall the
  fill did not put there. Largest drowned basin 0.361% of land to 0.083% on 718106 and 0.658% to
  0.122% on 99, against the Caspian's 0.249%; seed 42's round that cut no notch cuts one.
  The pass ceiling was re-derived from the retreat it now has, eight to ten, on the release line;
  forward-merged here it is left at the sixteen S1's metre-deep lowstand needs, because a pass that
  cuts more can only shorten the retreat and the loop leaves early when a pass finds nothing. See
  `OutletIncisionTest` and `GEOGRAPHY.md`.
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
- **Which basin is the largest drowned one is not stable, so a repair can raise the figure.**
  Cutting a sill that runs level to the water takes seed 99's largest drowned basin from 0.5362% of
  its land to 0.1183%, which is the repair working. On seed 718106 at 512 the same switch takes it
  from 0.2731% to 0.3240% — 1.10 to 1.30 times the Caspian's share — because the two runs do not
  measure the same body of water: with S1's 120 m stand and sixteen post-cut passes the basin the
  release line measured is already open, and cutting the level sills lets a neighbour of it join the
  sea, leaving a different basin the largest. Both figures are inside the guard's own allowance, so
  nothing is failing; what is missing is a measure of the drowned water that does not depend on
  which single body happens to be biggest — the same complaint `OutletIncisionTest` already makes
  about the largest lake in the land, and answers there by measuring the world's whole standing
  water. The drowned half has no such pooled figure. 2026-09-13.
- **A basin can be left standing at the waterline behind a sill at the waterline.** The post-cut
  outlet stops when it has cut a sill to the shoreline, correctly, and 10/5/23/22 hollows survive
  that on seeds 7/42/1234/99 at 512 over 15/12/189/47 cells. On Earth a barrier within a storm
  surge of the waterline is overtopped and scoured — the Bosporus is the case. E8 built the rule
  (cut the exit to a surge below the waterline, by the sea rather than any river, then re-label)
  and reverted it: it broke `DepositionTest`'s land pin, `GlaciationTest`'s ice control and
  `DeltaMouthTest`'s vacuity check, none with an Earth figure to re-derive from, to buy 1517 cells
  of 4.19 million at 2048. `WaterlineBasinTest` counts the population it would act on, which is
  also the population S2's rift subsidence will move. 2026-09-12.
- **A coastal rift's dry hinge shelf needs subsidence, not water.** Measured three ways now and the
  third is E8's: the author's trough on 718106 at 2048 keeps 29% of its flat floor wet, and 30% is
  the ceiling for *any* marine process, because only 2215 of its 7397 floor cells stand below the
  sea-level cut. It is already an arm of the sea — 1635 of the 2158 wet cells are ocean — so there
  is no sill to breach. To cover 60% of the floor the water must stand at 0.095 of the land's
  relief, about 760 m up, which is a perched lake behind a dam and is the pre-H5b world whose
  largest lake was four times the Caspian. E7 refused deepening the stamp and hashing sub-basins
  onto the floor on the same bar. What is left is subsidence that scales with how far the rift has
  opened (S2 in REALISM_AUDIT.md). 2026-09-12.
- **A cap that is the Caspian's *share of Earth* is a seventh of the Caspian.**
  `SeaConfig.enclosedSeaMaxKm2` is 52,600 km² and `GlaciationConfig.maxLakeAreaKm2` is 11,520, and
  both came from carrying a share of Earth's surface — the Caspian's 0.073%, Superior's 0.016% —
  onto a world of 72 million km² against Earth's 510. The lakes they are named for are 371,000 km²
  and 82,100. S1 turned both into areas, which is what made the question visible, and deliberately
  kept the value that reproduces today's behaviour: seven times the cap turns several more inland
  seas into land on every seed and moves coastlines nothing else in S1 touches. Which of the two a
  world a seventh of Earth's size should use is a question about what a fantasy world is, not about
  units. 2026-09-13, S1. K1 restated both as the shares their derivations name,
  `SeaConfig.enclosedSeaMaxShareOfSurface` and `GlaciationConfig.maxLakeShareOfSurface`, at the
  same values on the 12,000 km world, so on a world of Earth's size they are the Caspian and
  Superior themselves; the question stands for every world smaller than Earth. 2026-10-05, K1.
- **The height field has no absolute vertical scale, so the three parts of the ruler disagree.**
  `WorldScale` declares the land's relief above the shoreline (6,000 m), the sea's below it
  (10,000 m) and the raw height field's whole range (their sum, 16,000 m). The three are consistent
  only if the shoreline sits at 0.625 of the field, and it does not: it is a percentile of the
  *cells*, so where it lands in the *range* is an output. Measured on the standard seeds at 512 it
  sits at 0.395, 0.437, 0.477 and 0.554, which puts the metres one unit of the field is worth,
  read off the land, at 10,228 to 17,370 against the 16,000 declared — a spread of 0.64x to 1.09x.
  `UnitsTest` holds it inside a stated factor as a regression guard. Not closable by declaring
  anything; uplift and isostasy (S2) give the field a scale that does not move with the sea level.
  2026-09-13, S1.
- **The in-round outlet notch makes drowned basins larger, not smaller.** On seed 718106 at 512 the
  largest basin below the sea-level cut is 0.176% of the land with `ErosionConfig.outletIncision`
  off and 0.352% with it on: the notch cuts channels across ground that is dry at the lowstand and
  drowns when the sea returns, and those channels join hollows that would otherwise be separate
  basins. On Earth that is how the Bosphorus and the North Sea's Silver Pit work, so it is not
  obviously wrong — but it is the mechanism behind the one seed that now sits over the Caspian, and
  nothing measures it apart from this note. 2026-09-13, S1.
- **`NationsConfig.slopeResistance` and `terrainResistance` are dead.** Nothing reads either. The
  realm stage's cost surface was rewritten around catchments and the two were left behind, still
  serialised, still rescaled by `atResolution` until S1 stopped doing that. They are not given
  units, because inventing a unit for a knob nobody spends is worse than leaving it plain, and not
  deleted, because deciding what a realm should pay for a climb is a change to the realm stage.
  2026-09-13, S1.
- **A drawn river begins at its biggest headwater, not at its farthest.** `RiverStage.traceRivers`
  sorts channel heads by the flow each already carries and traces the largest first, so the course a
  `River` holds runs from that head to the mouth and the longest watercourse in the same catchment
  is drawn afterwards as a tributary stopping at the junction. The union of the drawn cells is the
  right network and the picture is right; what is wrong is any consumer that reads one `River` as
  one river. M1 measures how wrong, and it is half: over seeds 7/42/1234/99 at 512 the drawn courses
  cover **0.484** of the watercourses they stand for by length (0.465/0.531/0.487/0.458), and over
  the six audited seeds at 2048 **0.408** (0.367 to 0.451), where the share is 1.0 by definition — a
  river is its own longest watercourse. Hack's exponent over the same basins does not settle in one
  direction, 0.463 drawn against 0.507 on the terrain at 512 and 0.591 against 0.491 at 2048, so
  what is wrong is not a consistent scaling but which branch the trace happened to take. It matters
  for V3's labels, for anything quoting a river's length, and for what `RiverWidth` treats as a
  trunk. The repair is in the tracing: rank the heads by the length of the path below them rather
  than by the flow at them, or trace each mouth upstream along its longest branch. 2026-09-12.

- **Moglen's wet side flattens as the grid is refined.** R1's criterion has humid country carrying
  0.73 of the semi-arid drainage density pooled at 512 and 0.79 at 2048, and per seed the narrowing
  is larger than the pooled figure suggests: 1234 reads 0.81 at 512 and 0.97 at 2048, seed 7 0.80
  and 0.92. Every seed still turns the curve over, so the clause holds at both grids, but the margin
  is thinner where the grid is finer and the direction is consistent. The cause is in the criterion:
  it reads the gradient to a cell's own receiver, a finer grid resolves the steep ground orographic
  rain falls on, and the wet side therefore gains more from refinement than the dry does. Worth a
  measurement at 4096 before deciding whether it converges or keeps going. 2026-09-21, R1.
- **`EarthLikeness.strahlerStreamOrders` still walks the height order.** R1 moved the
  longest-flow-path walk onto `FlowRouting.drainageOrder` after the height order was shown to lose
  length on long paths — the drawn courses read 1.10 to 1.30 of the watercourse they lie on at 2048,
  which cannot happen. Strahler's ordering has the same shape of walk over the same tree and the
  same exposure, and it was left alone because Horton's ratios are asserted and passing and a chunk
  should not move a green bar in passing. What it would cost is one sort; what it might move is the
  bifurcation ratio, which would then want its own measurement of before and after. 2026-09-21, R1.

## Done

- **The cratons' relief and the sea's cut (TH1-1c's two decisions; done in TH1-3).** The water
  setting is now how much water the planet has, Earth's 1.3324e9 km3 times it, and the sea stands
  where the ocean's basins hold it, the floor brought to Earth's (Crosby and McKenzie's depth by age
  under Straume's pelagic sediment) before the cut was trusted; the crust is Earth's share of the
  planet whatever the water; and the cratons' relief is Earth's shields' pooled spread, 386 m
  (docs/DESIGN_LEDGER.md, TH1-3). The two entries as TH1-1c left them:
  - **The continental cratons' relief is three times Earth's shields' (TH1-1c, measured; a decision
    with the sea's cut below).** `TectonicsConfig.cratonReliefStandardDeviationMetres` (550 m, set
    above Earth's shields at S2 to carry the epeirogenic swells and keep the ice) leaves the history's
    craton interiors, more than 400 km from the crust's edge and never heated or stretched, with a
    standard deviation of 467 to 582 m over each world (seeds 7, 8, 22, 42 and 718106 at 512 rows),
    where ETOPO5 averaged onto the same grid gives 46 to 332 m over nine shields and platforms (median
    161: the Canadian 161, Fennoscandia 207, the Russian Platform 53, West Siberia 46, the West
    African craton 117, Yilgarn-Pilbara 134, Guiana-Amazonia 192, Dharwar 209, Kalahari-Congo 332);
    in the 200 to 1,000 km band 136 to 243 m against 37 to 169 m. The column under them is uniform
    (41 km, its own spread 5 to 31 m), so the whole spread is the noise. It is what floods a craton's
    dips into enclosed seas studded with its highs as islets, and much of what stands the dispersed
    worlds' land high: at 171 m, Earth's shields' median, seed 7's land falls from a mean of 797 m to
    686 (Earth's ice-free 675) and its 1 to 2 km share from 0.249 to 0.212. But on the assembled
    worlds at the slider's share it floods their flatter interiors more broadly (the shallow interior
    water on seed 8 from 0.117 of the crust to 0.170), so it is held for the sea's cut (the next
    entry). 2026-10-26, TH1-1c.
  - **The sea's cut holds the land at the slider's share whatever the cycle's phase (TH1-1c,
    measured; a decision for the maintainer).** The slider asks for the ocean's share of the planet,
    and the history's crust is sized for Earth's 0.29 of it drowned
    (`TectonicsConfig.continentalCrustSubmergedShare`). Earth drowns that share mostly at its
    margins (0.70 of its drowned crust within 300 km of the 2,000 m isobath, ETOPO5 at 512 rows); a
    dispersed world does too (seeds 7 and 42 on the TH1 merge: 0.62 and 0.66), but an assembled one
    has a third of the margin for its area and drowns its interior (seeds 8 and 22: 0.23 and 0.32;
    the site's world 0.27). Earth's own supercontinent stood at a low sea and its highstands came in
    dispersal (Heine, Yeo and Müller 2015, figure 3, read with the Cretaceous's broad seas). Read by
    volume instead, the water Earth has (1.34e9 km3 on ETOPO5 at 512 rows, 0.711 of the sphere)
    would leave seeds 8 and 22 at a sea share of 0.62 and 0.66 with their shallow interior water at
    0.004 to 0.033 of the crust, and seed 7 at 0.67; but every world's ocean at 71% holds 8 to 15%
    more water than Earth's (1.44e9 to 1.54e9 km3), its floor deeper on the mean, so a volume cut
    wants the ocean's depth checked first. Whether the slider should stand for Earth's water rather
    than its ocean's area is the decision; with it, the cratons' relief can come down to Earth's
    (the entry above). 2026-10-26, TH1-1c.
- **A lake's outflow could be discarded as a headwater stub** (2026-09-21, R1) — the course from a
  head fed only by a lake's open water was measured against `RiverConfig.minLengthCells`' eight, and
  an outflow within a few cells of its trunk was dropped with the scratchy headwater scratches the
  rule existed to suppress. Both halves of that are gone: the length rule is a hundred kilometres of
  ground rather than eight cells, and a cell below a lake outlet carries the whole lake's
  runoff-weighted catchment, which clears the channel-head threshold by orders of magnitude. What is
  left of the old note is that the criterion is still about the water and not about where it came
  from; `RiverCourseTest`'s `gaps` clause counts what is left.

- **`RiverConfig.maxRivers` was a count of courses, so the drawn network thinned on a finer grid**
  (2026-09-21, R1) — four hundred courses at 512 and four hundred at 2048 over sixteen times the
  cells, so the map drew a smaller share of its own network the further in it was generated: 0.484
  of the watercourses it stood for at 512 against 0.408 to 0.506 at 2048. The cap is gone rather
  than re-expressed as an area, because what it was for — keeping a wet world from becoming a
  thicket — is the renderer's job and the renderer already does it by Töpfer and Pillewizer's root
  law. `minLengthCells` went with it, replaced by `shortestDrawnCourseKm`.

- **Hack's exponent fell by nine hundredths between 512 and 2048, because the channel network was
  thresholded in cells and not in ground** (2026-09-21, R1) — T3 measured it and named R1; R1 made
  both ends of the fit areas of ground (`EarthLikeness.CHANNEL_SUPPORT_KM2` and
  `SMALLEST_HACK_CATCHMENT_KM2`) and moved the fit onto the network the generator itself initiates.
  The exponent is a clause again in `EarthLikeness.complaints`. The cure T3 declined — making the
  support area an area — turned out not to move Horton's ratios out of Horton's band, which is why
  it could be taken here: the same pair of thresholds read as ground gives 4.52 to 4.69 at the
  finer of them.

- **The generator's ocean was nearly all shallow** (2026-09-13, S2) — the oceanic hypsometric mode
  sat at about -390 m against Earth's -3,700, because the height field was renormalised to its own
  extremes and the shoreline was its 62nd percentile, so most water cells sat just below the
  waterline with a long tail to a few trenches. Two crusts of different density floating at two
  levels is what makes Earth's floor bimodal, and S2 models it: the mode is now at -3,233 to -4,229
  m over the five standard worlds, the curve has a trough between its two modes holding 0.086 to
  0.158 of the smaller one against Earth's 0.17, and both clauses are asserted in
  `EarthLikenessTest` where they were findings. What the same change did *not* fix is the shelf
  plateau, which is still 1,000 m and is now its own entry above.

- **The generator's ocean is nearly all shallow.** With the sea's own depth declared, the
  Earth-likeness suite reads the oceanic mode at about -390 m against Earth's -3,700: the height
  field is roughly normal and the shoreline is its 62nd percentile, so most water cells sit just
  below the waterline with a long tail down to a few trenches. Earth's floor is bimodal because two
  crusts of different density float at two levels, which is an isostatic fact and is S2's. The same
  cause puts the continental shelf at 1,000 m against Earth's 130. 2026-09-13, S1.
- ~~**A drowned valley's catchment is measured with square cells on a 2:1 world.**~~ Closed on every grid the application makes by the switch to square cells, 2026-09-29, Q6: since Q5 every size is a grid twice as many cells across as down, so a row and a column are the same length on the ground and a cell's width squared is its area, so the catchment's square kilometers are right and the bar
  still asks for about 39 cells of it; how the coast answers the calibration on the ground, which
  the entry asked for, is the drowned valleys' own chunk's if it is ever wanted. As it stood:
  `DrownedValleys` turns a cell count into square kilometres as the cell's *width* squared, and a
  cell of a square grid on a world twice as wide as it is tall is half that. The bar it feeds —
  `RESOLVED_SHARE_OF_A_CELL`, half a cell's width — is calibrated against that figure and comes out
  at about 39 cells of catchment at every grid, so correcting the area would double what a valley
  must drain and move every coast. Found while merging F17 onto S1's units, and left alone there
  rather than changed inside a merge: it wants its own measurement of what the coast does either
  way. 2026-09-13.

## Done

- **The temperature was a curve, so it could not hold a cap or give a continent a winter**
  (2026-09-13, W1) — the latitude curve with an exponent and two anchors is gone, and with it
  `equatorTemperatureC`, `poleTemperatureC` and `continentality`. In its place is a one-dimensional
  energy balance over 240 latitude bands, marched through 360 steps of the year for twenty years:
  insolation from the planet's own tilt, `A + B·T` out with North's slope and an offset fixed by
  Earth's 240 W/m² at 14 °C, a heat transport split between a Hadley cosine-squared and a
  storm-track Gaussian at 50°, and an albedo fitted to Earth's observed zonal planetary albedo that
  then follows the ice the model itself grows.
  Each band carries **three** reservoirs: an air column over its land (1.7 × 10⁷ J/m²/°C, soil plus
  air), an air column over its sea (1.04 × 10⁷, `c_p·p/g`), and a fifty-metre mixed layer under that
  (2.0 × 10⁸) coupled to the air above it by a bulk surface flux of 25 W/m²/°C — sensible 11.6 plus
  latent 13.4 from the standard bulk formulae at 8 m/s. The two air columns trade heat round the
  latitude circle at 8 W/m²/°C, a fortnight's exchange, and carry the meridional transport; the
  water carries none of it. A cell takes a blend of the two air columns, falling away from the coast
  with the 350 km e-folding Earth's own stations give; the water is read only where the sea freezes
  and where the march evaporates. Two readings of the year are kept per column, because Köppen's
  thresholds are monthly means and a degree-day sum is a half-year integral.
  On Earth's land fraction it reads 15.5 °C globally against 14, 26.1 at the equator against 27,
  1.7 at 60° against 0, and −15.6 at the pole against −20; land and marine air at 0/20/40/60 sit at
  26.2/26.0, 23.4/23.3, 13.9/13.9 and 1.5/1.8 against a lowland-station and a reanalysis
  climatology's 26.0/26.5, 25.0/24.5, 14.5/14.5 and −2.0/2.0, and the warmest month over the sea at
  26.7/26.0/19.2/7.9 against 27/27/19/7, inside a ±3 °C envelope. Warmest month against coldest at
  50-60°: land 38.7 °C against Earth's continental 34-38, marine air 13.0 against 8-11, water 6.9
  against 5-8. The poleward transport is 4.6/4.9/3.2 PW at 30/45/60 against Trenberth and Caron's
  5.3/5.0/3.3, and the model's cold-season ice edge lands at 60.4° N against Earth's zonal-mean 60.
  `glacialMaximumC` became a dimmer sun rather than a redrawn mask, so the poles cool 5.8 °C where
  the same forcing with the feedback off cools them 4.3, and the cap walks to 52.1° instead of
  53.6°. Sea ice is two saved masks at −1.8 °C on the *water*, the march takes nothing from a frozen
  cell, and the biome draws the pack that survives the summer: over seeds 7/42/1234 at 512 the cold
  season freezes 25–33% of the sea and reaches 55–58°, and the frozen sea takes 257–523 mm a year
  against 1,811–2,508 over the open water beside it. On the map, A6's own guard reads 40/52/51% of
  warm-current west-facing coast at 50–60° as temperate forest against its recorded 65/53/59, the
  boreal belt holds 6.7% of ice-free land against Earth's 11%, permanent ice 8.7% against Earth's
  10.1%, and `OceanCurrentTest`'s warm-against-cold coastal habitability reads +4.3/+5.5/+5.5%. The
  two anchors' old complaint — the equator 5 °C warm and 60° 3 °C cold — is answered by
  construction.
- **One unit of land elevation was six kilometres in the climate and eight everywhere else**
  (2026-09-13, S1) — `WorldScale` is now the only place a physical unit is declared: the map's
  width in kilometres, the two ends of its vertical range in metres and the years a hydraulic round
  stands for. The ruler chosen is the climate's 6,000 m, because a cell of the default grid is
  23 km across and 6,000 m is a cell mean where 8,849 is a summit; the sea gained a depth of its
  own, 10,000 m, so the hypsometry no longer has to carry the land's ruler past the shoreline. The
  two constants that disagreed took the figures they always claimed — 120 m of lowstand and a 130 m
  shelf break — read off the height field's own 16,000 m, because both are levels in that field
  rather than heights above the water or depths below it. They come to 0.0075 and 0.0081 where they
  had been 0.015 of a *measured* land relief, which was 0.0037 of the field on one seed and 0.0088
  on another; the world moved by that much, once, with the pins re-recorded in the same commit. The
  relief the Earth-likeness suite reads went from 11,913 m pooled to about 15,600.

- **A drawn river begins at its biggest headwater, not at its farthest** (2026-09-12, F15) — M1's
  finding, fixed in the tracing as it suggested: `RiverStage.traceRivers` now ranks channel heads by
  the length of the watercourse below them rather than by the flow at them, so the first course
  traced out of a catchment is that catchment's longest and every other branch is a tributary of it.
  Coverage of the watercourse each course stands for, over seeds 7/42/1234/99 at 512: **1.000**
  (worst 1.000 per seed) against 0.780 for the biggest-headwater order measured on the same worlds.
  M1's open entry, written on `main`, was struck when this merged there.

- **A trunk crossing a lake's narrow arm was drawn as a thread** (2026-09-12, F15) — the "strange
  thin squiggly connection between two thicker rivers" on seed 298405 at 1024 is lake 3: 61 cells of
  water, one cell wide, strung diagonally along the trunk of the map's biggest river system, painted
  as a dotted line of single water pixels with no river over it because the tracer stopped at every
  lake cell and the renderer refused to draw inside one. The lake's outlet was never the problem —
  measured, the accumulation below every lake on that world is 1.00 to 1.70 times the largest
  accumulation inside it, so the outlet has always carried its lake. `LakeResult.openWater` now
  distinguishes water two cells across from water one cell across, and the line runs through the
  latter. 237 channel cells over the four seeds at 512 stand under water one cell wide; 170 of them
  are now drawn, none before, and no drawn line has a break or a gap at one.

- **The rift-mouth valley: pocket, moats and terrace** (2026-09-12, E6) — the three things in the
  author's crop of 718106's southern rift turned out to be three different causes, found with the
  deposition log. The rounded-square pocket and the concentric crescent moats are the spoil's: the
  margin `headroom` allows an alluvial dam was measured in shoreline-relative units and spent as a
  height, so a dam could stand about four times higher than the no-uphill rule allows, and the rule
  it bounds has a flat for its fixed point anyway. Aggradation now stops at the slope the river
  needs to carry its load. In his window: 563 cells of ringed water before, none after; 2282 cells
  of standing water before, 1121 after, against 1535 with no deposition at all. The saw-tooth
  fringe and the forty-five degree comb are almost none of them the spoil's — 102 of the 145 cells
  are there with deposition switched off — and the dead-straight seaward front is none of it: the
  deposition-off terrain cut at the deposited world's own sea level gives the same 31-cell straight
  run, so what moved was the sea level, not the shape. That shoulder is E4's.

- **A lacustrine fan's floor is charged per cell** (2026-09-12, E6) — fixed as E5 had written it and
  reverted it: the floor is a fraction of the fan's rim, identical at 512 and held at every other
  grid. It surfaced as B4's resolution contract, where the drainage's lake area per unit of map was
  growing 2.38x between 512 and 1024; with the fan fixed it is 1.91x.

- **Square-cornered coastal lobes** (2026-09-12, E5) — the fan walk handed its own breadth-first
  step count to the acceptance rule as though it were a distance, and over eight neighbours a step
  count is the Chebyshev metric whose iso-lines are squares. The lacustrine fan, whose rule was
  "any ponded cell", therefore took the whole `2R+1` square around its inflow — the rafts with
  right-angle corners — and the sea lobe, which did shape itself by a cosine, compared that shape
  against the same count and came out a half-disc. Both now grow by Euclidean distance from the
  apex against a rim of four hashed harmonics, bent by the depth of the water they build into. At
  2048 on the author's two worlds the longest straight run of new coast falls from 34 cells to 13
  and from 30 to 15; at 512, per mechanism, the share of a fan's perimeter in runs longer than one
  lobe reach falls from 2.0%/1.8% to 0.7%/0.0%.

- **Channels pond into thin grid-bearing lakes** (2026-09-12, H5b) — the incision is now a pass of
  its own, walking the D8 tree from the outlets upstream so a cell's receiver is already final when
  the cell is cut, and refusing the part of the cut that would take it below: Braun and Willett's
  `z_i' >= z_r'`. The cap it replaces was written in shoreline-relative units and spent on the
  height field, so it had been letting a well-fed channel cell be cut by about twice the height it
  stood above its own receiver, every round. Census over the twelve rounds at 512: the incision made
  6383 / 10 / 5 such holes on 718106 / 42 / 7 and now makes none; the channel cells the map draws as
  standing water fall 1627 → 780, 106 → 54 and 323 → 265; the comb share at 1024 goes 2.4/4.9/2.6%
  to 2.2/4.4/1.7% and its bar 5% → 4.5%. The residual is the alluvial-dam item above.
- **Over-large filled basins, the drowned kind** (2026-09-12, H5b) — `SeaConfig.postCutOutlet` runs
  the breach again on the far side of the cut, over the basins the enclosure rule made, with the
  base-level limit lifted (the water behind one of these sills stands below the sea) and the cut
  continued back across the lake bed, which is the other half of a sill once the target goes below
  the old water surface. A basin whose outflow can take its sill to the waterline becomes an arm of
  the sea; one whose cannot keeps a lake below sea level, which is the Caspian. Largest drowned
  basin at 512 as a share of land: 718106 1.13% → 0.26%, 99 0.61% → 0.07%, 43 unmoved at 0.16%
  because its outflow cannot cut its sill. Asserted against the Caspian's 0.249% of land in
  `OutletIncisionTest`, `OutletResolutionTest` and `SeaLevelHistoryAuditTest`.
- **`LakesConfig.minCells` scales as an area** (2026-09-12, H5) — twelve cells at 512, 48 at
  1024, 192 at 2048, the same piece of ground at every grid; the 2048 sprinkle of ponds that 512
  never had is gone, and `OutletResolutionTest` holds at 512/1024/2048 on both of the author's
  seeds.

- **Lakes** (2026-08-23) — basins the flood had to raise are now standing water, with rivers
  running in and one leaving at the outlet. Took uphill-looking river segments from 13-20% down to
  12-14%; what is left is shallow filled ground below the lake depth threshold.
- **Straight plate-edge cliffs** (2026-08-23) — the resolution picker in both UIs changed the grid
  with a plain `copy(width = ...)`, bypassing `atResolution`, so every setting measured in cells
  stayed at its 512 value. At the desktop default of 1024 that made mountain belts half their
  proper width and the plate-base blur half its radius, surfacing plate edges as ruler-straight
  cliffs. Both UIs now go through `atResolution`, whose contract `ResolutionScalingTest` pins.
  Mountain belts also got a flat-crested profile instead of a knife edge, a width that swells and
  pinches along their length, and deeper along-strike sag so a long belt breaks into massifs.
- **GPU acceleration** (2026-08-23) — erosion runs on the graphics card behind an opt-in toggle,
  through a single `ErosionAccelerator` seam so the engine still knows nothing about hardware. 55x
  on an RTX 3070 Ti. The terrain differs from the CPU's by about six parts in a million, which
  changed no coastline cell, river or border on the seed tested — but a guarantee is not an
  observation, so a GPU world saves its terrain rather than its seed alone. The same seam replays
  that stored terrain on load, so the file opens identically on a machine with no GPU at all.
- **Android build retired** (2026-08-23) — a phone's memory ceiling capped exports at a fraction of
  what the pipeline produces, and erosion wants far more compute than a handset gives. The engine
  never depended on Android, so removing `:app` touched no generation code. Export now offers PNG
  or WebP; WebP is a quarter the size but not lossless, and `ExportSmokeTest` records what that
  costs.
- **Web front end and WebGPU** (2026-08-24) — the interface moved into a shared `:ui` module and
  `:web` runs it in a browser: local storage for saves, downloads for export, WGSL compute for
  erosion. 70x on the erosion sweeps against the browser's single thread, agreeing with the CPU to
  seven parts in a million. Bringing it up cost two false starts worth remembering: Compose puts
  its canvas inside a shadow root, so the page looked dead when it was working; and `target` is a
  reserved word in WGSL, so both shaders silently failed to compile and every dispatch was a no-op
  that returned a buffer of zeros as if it were terrain. Shader compilation is now checked.
- **Hydraulic erosion** (2026-08-24) — stream-power incision, interleaved with the thermal sweeps.
  Rivers now run in valleys they cut rather than in whatever hollows the noise left: measured, the
  banks stand twice as high above the channel as before. Flow routing moved into `FlowRouting` and
  is shared with the river stage, so the valleys erosion carves are the ones the rivers later find.
  Costs about 10 seconds at 2048.
- **Desert latitude** (2026-08-24) — deserts now sit where the horse latitudes are: 99-100% of
  desert falls in 15-45 degrees on all four audited seeds, against 43-97% before and 34% in
  aggregate. Two changes, both about mechanism rather than tuning. The latitude bands now scale the
  rain *rate* during the march instead of multiplying the finished totals, because a post-hoc
  multiplier cannot put rain back into air already wrung out by a mountain. And land now returns
  moisture to the air, scaled by that same band, so a rain shadow recovers downwind in the tropics
  and stays arid in the subtropics. `GeographyAuditTest` asserts the placement now rather than
  merely printing it.
- **Erosion** (2026-08-23) — thermal erosion, as its own pipeline stage between tectonics and sea
  level. Halves the land sitting in thin strips on seed 234475, from 0.4% to 0.2%, and gives belts
  flanks instead of walls. Critical slope is held per unit of map rather than per cell so terrain
  wears to the same shape at any resolution, and the sweep count scales with the grid for the same
  reason. It is now the most expensive stage in the pipeline at 52% of a 2048 generation.
- **Ocean currents** (2026-08-23) — surface flow is solved for rather than drawn: wind stress has
  a curl, and the stream function satisfying that curl inside a closed basin *is* a gyre. Poleward
  flow arrives warm on 85% of samples and the anomaly reaches ±7°C, which is the right order for
  a western boundary current. Sea temperature feeds evaporation and coastal climate, two new map
  layers draw the currents and the wind belts, and coastal habitability now answers to both — warm
  water for the harbour, cold upwelling on a shelf for the fishery.
- **Geography audit** (2026-08-23) — see [GEOGRAPHY.md](GEOGRAPHY.md). Rules checked with
  `GeographyAuditTest` rather than assumed. Capital siting was the one clear violation and is
  fixed; the remaining deviations are recorded below.

- **Full-world saves** (2026-09-11) — a save now stores the finished world rather than the recipe
  for it: an uncompressed JSON header (format version, config, overrides, labels, which front end
  wrote it) followed by one gzipped binary section per stage's result, laid out by `WorldCodec` in
  `:cartography` so every front end reads and writes the same bytes. Gzip takes a 1024 save from
  98.7 to 38-40 MB and a 512 save from 24.7 to 10.4 MB (2.36-2.57x); id maps compress 136-1010x,
  height fields barely move at 1.1x because they are noise by construction. The web library moved
  off `localStorage`, which cannot hold a full save, onto IndexedDB with a headers store so the
  listing never deserialises an array; a round-trip through it comes back byte-identical at 729 KB,
  85ms to write and 61ms to read. A version-2 seed-only save still opens and regenerates from its
  seed exactly as before, and — since A1 added four climate sections and broke every save written
  before it — a save missing a section a later build added now regenerates that stage and
  everything downstream instead of refusing to open. Cross-platform bit-identity between JVM and
  Wasm is no longer required for a save to be portable, so CI's JVM-vs-Wasm fingerprint comparison
  is informational now (`continue-on-error`, printed as a warning annotation) rather than a gate.

- **Climate realism** (2026-09-11) — temperature and rainfall now run twice, for the local warm
  season and the local cold one, with the thermal equator migrating `seasonalTilt` (10°) toward
  whichever hemisphere is in summer: at 35°, land swings 13.1°C through the year against 2.9°C over
  open sea. Seasonal amplitude scales with distance from water — a 50° interior swings 7.5°C more
  than a coast at the default `continentality`, 0.2°C more with it off. Wind gained a meridional
  component, trades toward the equator and westerlies toward the pole, so the rain march advects
  along a vector instead of scanning rows; riding the migrating thermal equator, that is the
  monsoon, measured unclamped at 4.07% of land on seed 26 (was 2.93% under the old rainfall clamp).
  Rainfall is calibrated to approximate mm/year — seed 42's wettest windward coast lands near
  3000mm, its desert cores at 89-190mm — instead of rescaled per world, so deserts genuinely differ
  by seed: 0.99-6.14% of land, a 6.2x driest-to-wettest spread. The temperate/continental/tundra
  boundary now reads the coldest and warmest month, Köppen-style, instead of the annual mean: 50-60°
  west-facing coasts went from 0/0/0.1% forested to 65/53/59%, while interior taiga at the same
  latitudes held at 100/97/96%. Two new biomes, Mediterranean and monsoon forest, come out of the
  seasonal contrast rather than the annual total.

- **Terrain realism** (2026-09-11) — oceanic crust now carries a continental shelf: after the
  sea-level cut, near-coast sea floor remaps onto a shallow platform, measured at 100% shallow
  within `shelfWidthCells` of a coast against 60.3% unremapped, falling to 0-2.5% beyond twice that
  distance, with zero land cells moved on any seed. Convergent boundaries are classified by crust
  pair instead of sharing one profile: an Andean margin (narrow coastal range, volcanic arc inland
  of its trench), a collision plateau (broad and flat, 3.47x broader for its height than a margin,
  against 0.72x with one shared profile), an island arc, plus continental rift valleys and hotspot
  seamount chains on over a third of oceanic plates. Hydraulic erosion now deposits what it carries
  instead of only removing it — floodplains, alluvial fans, and deltas at 68 river mouths on
  seed 42 — with incision balancing deposition plus sediment lost to the sea to the last float
  (0.0000% off). Where the provisional annual mean sits below freezing, ice carves U-shaped
  troughs, cirques and moraine-dammed basins into the valleys the rivers already cut: 12.36 lakes
  per 10k cold cells against 0.99 per 10k temperate ones (12.47x), 0.00x with glaciation off.

- **JVM and Wasm had drifted apart, and CI said so for two weeks** (2026-09-10). Every
  commit since the basin rework failed the cross-platform fingerprint check: terrain, land and
  rivers identical, but 14 realms on the JVM against 13 on Wasm. Nobody looked at CI. The cause
  was `HashSet<Int>.toIntArray()` for catchment neighbour lists - the JVM iterates a hash set in
  bucket order and Kotlin/Wasm in insertion order, so every `firstOrNull`, tie-broken
  `maxByOrNull` and flood-fill cutoff downstream quietly followed its platform. Neighbour arrays
  are now sorted at construction and HashMap picks tie-break on key; both platforms agree on all
  six fingerprint lines again. The README has carried a CI badge since 2026-08-23 - it was red for
  the whole fortnight and nobody looked at it, so a badge is not the answer. GitHub can email on
  workflow failure (Settings -> Notifications -> Actions); that is the setting to turn on.

  Fixing the order changed which realm won the growth race, which surfaced two things the old
  hash order had hidden. Seed 7 produced a realm holding 42% of the world, because the seeds of
  its largest landmass all sat at one end and the far end had a single bidder - seeds are now
  spaced two rings apart, as the culture stage already did. And a nineteen-cell sovereign state on
  seed 42 turned out to be enclave dissolution keeping the capital's sliver and giving the country
  away - a realm now keeps its largest piece and the capital moves to it.

  The lesson is process, not code: a red pipeline is only useful if somebody reads it.

- **A peoples layer** (2026-08-24) — a map of who lives where, separate from who rules where.
  Realms are grown from catchments because a state's reach is about ground it can hold; a culture
  spreads through country that *resembles the country it came from*, so it follows a grassland belt
  or a river system and stops where the climate turns, not where a border was drawn. Cost is
  measured against the hearth rather than the neighbour, since against the neighbour every step is
  a small change and a chain of small changes walks a steppe people into a rainforest.

  The point of the layer is that it disagrees with the political one, so `CultureRealmTest` measures
  that rather than assuming it: peoples span 1.4-1.9 realms each, and 70-100% of cultural frontier
  runs *inside* a country rather than along its border. Its mirror figure - peoples per realm - is
  reported but deliberately not asserted, because cultures are roughly twice the size of realms and
  most realms therefore sit inside one culture by simple geometry; on seed 7 it lands at 1.15, and
  asserting on it would be fitting a threshold to the last run.

  Two false readings on the way, both the same shape as the old WebP test. Hostile ground was
  treated as impassable, which stranded everything behind it; it is now dear to cross and drawn
  empty. And the coverage guard measured settled land against *all* land, which made a correct map
  of a world that is a third ice sheet look like it had abandoned a third of the world - it now
  measures against habitable land, where 97-98% is settled.

- **Stage reuse switched on** (2026-08-24) — `WorldGenerationEngine` could already skip any stage
  whose settings had not changed, but no app ever passed it the previous world, so every slider
  nudge re-ran erosion. The UI now hands the old world back: toggling wilderness at 512 went from
  1375ms to 170ms, and the gap widens with resolution because erosion scales worst.

  Switching it on first meant fixing it. A stage is guarded on its own config section, and three
  stages read a section they were not guarded on — erosion reads `seaLevel` (hydraulic routing
  needs a shoreline), ocean reads `climate` (the gyres are driven by the wind belts), rivers read
  `lakes` (same depression fill). Each would have served a stale result. `IncrementalReuseTest`
  compares reuse against a fresh generation for a change to every config section in turn and was
  shown to fail on all three before the fix. Its first version passed the lakes case vacuously,
  because the world it tested had no lakes — the base config now asserts it has lakes, rivers,
  realms and landmarks to compare.

- **Realms built from drainage catchments** (2026-08-24), replacing cell-by-cell expansion.
  Borders were near enough to arbitrary before — 1.14x as likely to follow a river as blank land,
  1.09x on ridge crests — and tuning could not fix it, because a cheapest-path border lands where
  two cost fields meet and expense shifts that meeting point without ever making a line *follow* a
  feature. A local relaxation pass was written and thrown away for the same reason: 352 flips in
  three rounds, 421 in ten, ratios unmoved.

  Building from catchments answers it by construction. The edge of a catchment is a watershed and a
  watershed is a ridge, so a border between two units runs along high ground because there is
  nowhere else for it to run. Three things had to be added on top of the basic idea:

  - **Trunk splitting.** A catchment contains its river, so on the first version every frontier was
    a divide and rivers became *interior* — the river ratio fell to 0.60, meaning borders started
    avoiding them. Cutting large catchments along their trunk, left bank from right, restores the
    other kind of border. Real frontiers are both: the Pyrenees are a divide, the Rio Grande is a
    river.
  - **Strait crossing.** Catchments only border their neighbours on the same landmass, so realms
    could not reach an island or a second continent at all and rendered them blank. Coastal cells
    now look a short way straight out across water for a far bank. Crossing costs something, because
    at no cost one realm island-hopped an entire archipelago and held most of the world.
  - **Enclave dissolution.** A race between realms leaves debris — ground reached late by a realm
    whose route home was then taken by someone else. Pockets you can walk out of are given to
    whichever neighbour surrounds them most; overseas islands, which you cannot walk out of, stay.
    Done on cells rather than catchments, because a catchment cut along its trunk can leave a bank
    in two pieces: a unit-level version removed almost none of them.

  Measured now: borders follow rivers 1.38-2.09x and ridge crests 1.23-1.53x, all land is settled,
  realm sizes span roughly 40:1 largest to median, and inland enclaves are down from 16 to 0-1 per
  world. `RealmSpreadTest` and `BorderRealismTest` hold the figures.

- **Distance fields are Euclidean.** The chamfer transform behind distance-from-water
  (continentality), the plate-boundary profiles and the continental shelf measured an octagonal
  metric: a walk over the grid that costs 1 along an axis and sqrt(2) along a diagonal, exact on
  those eight bearings and up to 8.2% long in between, so every contour of the field was an octagon
  and every feature cut from it inherited the facets. `JumpFloodDistance` replaces it with a
  jump-flooded Euclidean field — the source's coordinates are propagated instead of a path length,
  so the distance reported is the straight line to a real cell — and is exact against a brute-force
  nearest-source search, not merely close. Measured: on one source cell the iso-contour's eight-fold
  component falls from 8.3% of the radius to 0.4% (floor 1%); on seed 42's shelf break the chamfer
  contour stood 4.8% too far out on average, 7.6% at 22.5 degrees off the axis and 0.4% along it,
  an eight-fold component of 3.0% against nothing. Costs 23/93/367 ms at 512/1024/2048 against the
  chamfer's 6/33/110 — under 1% of a 2048 generation for all three call sites together, which is
  why the GPU half of G4 was not built. Plate assignment keeps the chamfer transform on purpose:
  only the nearest-seed label is read there, so the metric decides a partition rather than a
  contour. 2026-09-12.

## Open

- **Habitability decides which cells are on a river by a rule the map no longer draws by.**
  `NationStage.drawableRiverFlow` counts a cell as riverine where its accumulated runoff passes
  0.0006 of the world's own total, which was `RiverConfig.sourceFlowShare`'s default until R1
  retired it. The map now draws a channel where the ground can cut one, so the two answers part
  company — most visibly on a bare steep hillside, which carries a channel and has never been a
  place to live. Whether habitability should read the channel mask instead is a question about what
  a settlement wants from water (discharge it can drink and float a boat on) rather than about the
  drawing, and answering it moves every realm on every map, so it wants its own measurement and its
  own guard. The older half of this entry stands too: the figure is a constant and not the setting,
  so it was already not what a moved slider drew. Since chunk 6 the runoff it sums and the discharge
  it compares with are both `Runoff.annualWeightMm`, in millimetres, so the two are at least in one
  unit. 2026-09-12, restated 2026-09-21 at R1 and 2026-09-25 at chunk 6.
- **`ClimateStage` still says the river and realm stages read its 0..1 rainfall.** The comment above
  the normalised copy in `ClimateStage.generate` lists `RiverStage`'s and `NationStage`'s runoff
  weighting among the copy's consumers; since chunk 6 both read `precipitationMm` through
  `Runoff.annualWeightMm`. Left for the chunk that corrects that stage's divisor KDoc, since chunk 6
  was not to edit the climate stage. 2026-09-25.
- **Realm governments are decided by cell counts, not areas.** `Atlas.government`'s empire and
  free-city bars count cells, so the same world exported at a finer grid promotes every realm: the
  `minCells` class of defect again. Express them as shares of the land and pin with the resolution
  contract. Found by the C2 sweep. 2026-09-12.

- **Cold currents should suppress rain-out, not only pickup.** H4 scales the moisture march's
  over-sea pickup by sea-surface temperature, which is physically right and measurably tiny
  (-0.8% on a cold coast) because the march saturates before landfall. The Atacama and the Namib
  are as much the cold sea stabilising the air as less evaporation: over a coast washed by a cold
  current, scale the release rate down (a marine inversion) so the moisture passes inland. Guard
  on a subtropical west coast with a cold current: a coastal desert appears. 2026-09-12.
  Built as `ClimateConfig.marineInversion` by W3 and recorded as not delivered; with 4a's solved
  gyres the cold water is on the west coasts but mostly poleward of 35 degrees, and the inversion
  and the upwelling that makes Earth's cold coasts cold are chunk 4b's. 2026-09-26.
- **D8 holds a bearing on smooth slopes.** On a planar hillside a drawn river runs 20-35 cells in
  one of the eight grid directions before it bends (seed 59758 at 2048, (34,1095) to (68,1095),
  drops 3e-3 to 9e-3 per cell), because steepest descent on a plane always picks the same
  neighbour. Real channels wander. The cure is a routing that carries direction between cells
  (D-infinity, or D8 with a seeded low-amplitude perturbation of the surface it reads), pinned
  by a straight-run guard against the current figure. Found 2026-09-12.
- **The trench is a plane, so the sea cuts a subduction margin in a straight line.** Restated at E7,
  which measured the window rather than inferring it: 718106's southern "rift" valley at 2048 is an
  **Andean margin**, with not one of its 38,750 cells on a continental-rift boundary, so the 31-cell
  straight run of coast and the pale bench of constant width down its west side are not E4's
  half-graben. They are the trench, whose profile is `trenchDepth * strength * narrow` — a function
  of the distance to the boundary and of nothing else, which is a plane along strike, and every
  contour of a plane is a straight line. Every other belt's stamp varies along its own length,
  though the collision belts the map draws do not (the next entry).
  Giving the trench the same swell was written, run and reverted: at `rangeVariationCycles`'s
  wavelength (`rangeVariationWavelengthKm` since K1, 923 km; about 160 cells at 2048, against a bench 30 cells long) it slides the coast onto a
  different straight contour instead of bending it, and the window went from 108 cells of thin
  grid-bearing water and a 31-cell run to 146 and 39. Wants a shorter wavelength on the trench, or
  dissection of a coastal plain too flat for the hydraulic rounds to cut. E4/B2's geometry.
  2026-09-12, measured at E7.
- **A collision belt is drawn as a ruled wall, because the uplift rate is a clamp of its stamp (rule
  13).** Seen on the review renders of 969495 at 2048: a belt running north-east with straight,
  parallel sides and a smooth flank of constant width, the same before and after the implicit
  incision. The stamp is not what the map draws. `PlateStage.recordUpliftRate` gives a cell its
  class's full rate wherever the stamp stands above `crustAgeReference` (650 m). That takes in 86 to
  89% of 969495's collision cells with a rate, and 54 to 92% on seeds 7, 42 and 718106. The erosion
  then lifts that footprint by 248 m a round for twelve rounds, so the finished belt is the rate's
  mesa. It is a contour of a stamp that is a function of distance from a warped bisector, times
  width noises 706 and 1,714 km long. The rate drops the pair's convergence (the belt reported
  converges at 0.25 and rises as fast as its 0.73 neighbour), the swell of `rangeVariationWavelengthKm`
  and the roughness. Measured on that belt at the renders' configuration, over 780 km: width 254 km
  with a coefficient of variation of 0.055; edges within 5 to 6 km rms of a straight line; a
  boundary within 12 km of its chord for 974 km; and a flank 37 km wide, varying by 4 to 6 km.
  Earth's most regular front, the Himalaya, is a small circle of radius 1,696 km (Bendick and Bilham
  2001), and stays within 12 km of a chord for only 403 km. On the app's configuration, 10 of the 14
  belts on land on 969495 at 2048 and seeds 7, 42 and 718106 at 1024 have an edge straighter than
  that. The geometry guard misses it: its runs break at 1.1 cell widths, and dissection breaks the
  contour long before the belt bends. The repair, in order:
  1. the rate in proportion to the stamp at a reference convergence, with `IsostasyTest`'s
     derivation re-stated;
  2. convergent runs segmented along strike on `arcAlongRun`, as rifts are, with each segment's
     width, height and front offset drawn from the detachment-strength and shortening variation that
     makes Earth's salients and recesses (Macedo and Marshak 1999; Jordan et al. 1983; Isacks 1988),
     and crests stepped en echelon where the pair is oblique;
  3. convergence projected on the local boundary normal;
  4. a straightness clause at hundreds of kilometres, shown failing on this belt.

  The graphics-card path is specified with the rate. Note: the review render set was built with
  `WorldGenConfig(seed, size, size)` outright rather than through `atResolution`, so its belts are a
  quarter of the app's width at 2048 and its boundaries straighter still. 2026-09-26, found on the
  Fix 3b review renders.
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
- **The ocean's heat carries water colder than sea water can be.** On 969495 at 2048, a shelf
  8 m deep at 46.8 N, open all year, whose latitude's annual water is 10.1 C, holds water at
  -3.1 C (an anomaly of -12.3 C; -3.45 and -13.1 with upwelling off), carried there by 4a's
  currents; the map's coldest anomaly, -13.6 C at 43.3 N with upwelling off, is the same patch. The
  heat solve (`OceanHeat`) relaxes toward the energy balance's annual `water`, which under sea ice is
  the ice's own surface (the frozen band's two meters of ice), far below the -1.8 C at which sea
  water freezes (`EnergyBalance.SEA_FREEZING_C`), and it advects that value as if it were liquid
  water. Beneath ice the liquid layer sits at its freezing point, and that is what a current can
  carry away from the ice. The upwelling's risen water already respects the bound (4b-1); the
  solve's own target and the water it transports do not. Wants the liquid water's temperature
  separated from the frozen surface in the ocean's target, with the ice surface kept for the
  climate's frozen marks, and a guard that no open-water cell's solved water falls below the
  freezing point. 2026-09-28, found on the 4b-1 merge's 2048 audit.
- **A rift that meets the coast should be drowned across its whole width.** A half-graben's floor is
  a wedge and the water in a coastal one stands at the waterline, so the hinge shelf is dry: the
  author's trough on 718106 at 2048 keeps 38% of its flat floor under water and shows the rest as a
  lacustrine plain. The Gulf of California and the Red Sea are drowned right across, because a rift
  that has opened that far has thinned its crust under the whole trough. Two repairs measured and
  refused at E7: deepening the stamp (at `riftDepth` 0.35 the floor reaches 43% wet but the rift
  becomes one continuous deep axis and seed 718106's standing water halves, 17,412 cells to 8,200,
  with its deepest rift lake falling from 24.2% of the land's relief to 2.4%); and a hashed chain of
  sub-basins on the floor (takes the trough to 38% wet and leaves the world's water and hypsometry
  alone, but at every amplitude from 12% to 45% of the segment's depth it leaves a closed basin
  below the sea-level cut the post-cut outlet cannot open — seeds 718106 and 99 at 0.46-0.54% of
  their land, about twice the Caspian's share of Earth's, over `OutletIncisionTest`'s bar). Both
  are standing in for subsidence that scales with how far the rift has opened: S2 in
  `REALISM_AUDIT.md`. Note for whoever takes it: the outlet is the binding constraint, so the
  sub-basins may be affordable once a drowned basin's outlet can finish its cut. 2026-09-12, E7.
- **The ice's own added water is still charged per cell.** With the drainage's share separated out,
  `GlaciationTest`'s resolution case measures the ice adding 2 cells of standing water at 512 and 46
  at 1024 on seed 718106 — nearly six times as much per unit of map, on a count too small at 512 to form a
  ratio. The drainage's own share keeps the 2.0 contract at 1.92. B4's. 2026-09-12.
- **Saw-tooth lake shores and forty-five degree bars.** Thin one- and two-cell bars of water along
  the flow grid fringe the lakes in 718106's southern rift at 2048: 107 cells in the author's
  window, of which 102 are there with deposition switched off entirely, so they are the depression
  fill's or the routing's rather than the spoil's. Not yet traced further. 2026-09-12.
- **Lakes never feed the moisture march.** Lakes are decided two stages after the climate, so no
  lake evaporates into the air above it: no lake-effect rain downwind of a Caspian or a Great
  Lake, and the interiors that used to drink from H5's spurious sea pockets are drier now that
  those are land. A provisional lake mask from the filled surface before the march (the way H2
  runs a provisional climate before the ice) is the cure; W3 in REALISM_AUDIT.md. 2026-09-12.
- **Nested crescent lakes down a hotspot cone.** On 718106's southern rift at 2048 a cone carries
  a round crater lake and, below it, a stack of crescent-shaped lakes that are the cone's
  terraces ponded at successive fill levels. Whether the terraces are E3's supersampled stamp or
  the fill stepping down a smooth slope is not yet measured. 2026-09-12.
- **The lowstand roughens every coast.** H5's base-level fall cuts every shoreline, not only the
  ones a river reaches, so the rise floods a fringe of small bays round whole continents. Earth's
  drowned coasts are indented where the rivers are and straight where they are not; the repair is
  to scale the stand's effect by local drainage, or to let K1's wave climate smooth the coasts that
  drift would (REALISM_AUDIT.md). Recorded by H5, 2026-09-12.
- **Hotspot cones on land are eight-sided.** At low ocean coverage an oceanic plate's hotspot chain
  surfaces as volcanoes and each reads as a faceted cone. Seen on seed 718106 at 62% ocean, 2048.
  E3 showed the cause is not the distance metric — the stamp's falloff was always Euclidean — and
  supersampled the stamp; G4 has since made every other distance field Euclidean too, so if the
  facets are still there the remaining suspect is erosion cutting radial gullies along the eight D8
  bearings down a symmetric cone. Not re-checked at 2048 since E3.
- **The resolution-consistency guard no longer has a statistical form.** It began as mean slope
  away from plate boundaries; erosion invalidated that, and reintroducing the bug it was written
  for showed it no longer caught it. Measuring belt reach directly does not work either, because a
  256 grid and a 512 grid genuinely are different worlds once erosion shapes them. `PipelineTest`
  now reports the figure instead, and `ResolutionScalingTest` pins the contract that actually
  matters. A metric that discriminates the real bug would still be worth having.
- **Match the visual style to the site.** Requested 2026-08-25 for the next version. The app
  currently uses stock Material 3 colours, which sit oddly next to the site it is embedded in. The
  theme is set in one place — `MaterialTheme` in the web and desktop entry points — so this is a
  colour scheme rather than a rewrite. Worth taking the palette from the site's own CSS rather than
  eyeballing it, and worth checking it against the nine map styles, which carry their own colours
  and should probably stay as they are.

- **Tectonic drift.** Requested 2026-08-23 as a stretch goal and not started. Plates already carry
  a drift vector, but it only classifies boundaries — nothing moves. Simulating it would mean
  stepping plates across several frames and accumulating the terrain each step, so a range records
  where a boundary *was* as well as where it is, and a coastline can carry a rifted margin that
  matches another continent's.
- **Territory editing on the map.** `WorldOverrides.territory` is saved, applied and rendered, but
  there is no gesture to reassign a cell. Realm statistics also would not recompute after an edit.
- **8192 exports.** Untested. 4096 peaks at 2.0GB, so 8192 would want roughly 8GB — inside the
  12GB heap, but the FFT buffers may not be.
- **Landmark placement is single-threaded** at ~18% of generation time. Parallelising it means
  replacing the sequential RNG in its per-cell scoring with a position-derived hash, which would
  change which sites a given seed produces.
- **Island-arc ridges run dead straight** where a real arc bows convex toward the subducting
  plate — seen on seed 1234 as a bar across the centre and a spine down the north-east. Worth a
  curvature term along strike when someone next opens `PlateStage`.
- **Faint rainfall banding at circulation-belt seams.** Seed 42's annual rainfall carries a visible
  horizontal band across the northern continent where two belts meet. A wind-band seam, worth a
  look when `buildWind` is next opened.
- **The sea never drowns a glacial trough.** A fjord is a trough the sea has flooded, and flooding
  one means re-cutting the sea-level percentile, which moves every other coastline on the map. So
  `GlaciationStage` grades its marine troughs down to the waterline instead: the depth and the
  islands are there, but high-latitude coasts get none of the long narrow inlets fjords actually
  are. See GEOGRAPHY.md's "Known deviations".
- **The colour-blind style draws a coastal desert dark olive.** Its ramp starts at #2B2E1C, whose
  green channel is three of 255 above its red, so a desert at the shoreline is the one place on any
  style where sand reads as vegetation — and it must, because that ramp is ordered by lightness and
  cannot spend any of it on climate without breaking the promise it exists for. Measured at F13:
  45% of the desert cells of seed 234475, which is the same 45% it was before the chunk. Fixing it
  properly means a second ordered ramp for arid ground whose stops are also 8.00 CIEDE2000 apart
  from each other under both deficiencies, which is a palette exercise rather than a rendering one.
- **The sky model doubles the processor's raster.** Twenty-four horizon samples a land pixel against
  the single lamp's four central differences: about 0.44 s against 0.21 s at 2048 and 1.65 s against
  0.81 s at 4096, measured on seed 42 at F13. The desktop draws exports on the graphics card, where
  it costs nothing measurable, but the browser has no raster device and pays it in full. If it ever
  matters, the horizon is separable — one sweep along each of the eight bearings with a running
  maximum is O(1) a pixel instead of three samples — at the cost of the two paths no longer being
  the same arithmetic per pixel.
- **Aerial perspective was written for F13 and taken out again.** The plan asked for the low ground
  to be veiled slightly toward the paper; it was built, rendered and reviewed, and it cost the
  relief more contrast than the haze it stood for was worth — aerial perspective is a painter's
  device for an oblique view, and a map is a plan. If it ever comes back it should be a style's own
  decision, declared like the biome wash, rather than a physical claim about the air.
- **The graticule's figures are ink on the sheet, so at fit they shrink with it.** Found by F14.
  Everything an export needs is on the sheet — the grid, the figures, the scale bar — which is the
  right answer for a printed chart and means that on screen at whole-world scale a 2048 sheet's
  eleven-pixel figures come down to five. That is what a printed map does too, and the reader zooms;
  but a live view could draw the figures in screen space at a constant size instead. It would need
  the graticule's geometry projected into the pane by the front end and a second drawing site for
  the numerals, which is exactly the divergence `MapImage`'s one Skia path exists to avoid, so it
  waits for a reason better than tidiness.
- **The overlay is baked into the sheet, so zooming past 1:1 magnifies the ink with the raster.**
  Also F14. The traced coast is a line rather than a staircase at every zoom, which is the win; but
  it is a line drawn at the sheet's resolution, so at four times zoom it is a soft two-pixel line
  rather than a crisp one. Drawing the overlay in screen space over the scaled raster would fix it
  and is the same second-drawing-site problem as above. A cheaper half-measure, if it is ever worth
  it: re-raster at the zoomed resolution over the visible window only.
- **The traced coast does not wrap the east-west seam.** F14 traces on the grid as a sheet, so a
  landmass crossing longitude 180 has its outline stopped at the two edge columns rather than
  carried round. The raster's own coastline pass does wrap, so the difference is one column of
  pixels at each edge and nothing has been seen of it; a wrapping tracer would have to split every
  ring that crosses the seam for drawing anyway. `RiverSegment` already carries the split-at-the-seam
  trick if someone wants to copy it.
- **The scale bar is drawn on every picture export.** F14 puts it on anything that goes through
  `Exporter.export` or the web's equivalent, because a PNG has no legend beside it. Nobody has asked
  for a way to turn it off; if someone wants a clean plate, it wants a switch beside the format
  chips rather than a Cartography mark, since it is a property of the export and not of the map.
- **The energy balance costs the browser a second or two of every generation, whatever the grid.**
  It solves 240 bands through 360 steps of twenty years, and a generation solves it eight or nine
  times: once for the map's own climate, once for the ocean stage's sea-surface temperature, once
  for the provisional field the glaciation stage freezes on, and five or six more inside the secant
  search that finds the dimmed sun `glacialMaximumC` asks for. None of that shrinks with the map,
  so on a 128-cell world in Wasm it is nearly the whole generation: `GenerationProgressTest` was
  timing out against Mocha's two-second default until W1 hoisted the band albedo out of the step
  loop, and the 2.0.3 stages pushed it back over. The timeout is sixty seconds now, which is what a
  timeout should be for a case that generates a world.
  Two repairs, both larger than the merge they were found in. Three of those solves are the *same*
  computation with the same inputs and could be one, which needs the zonal climate threaded from
  the engine through the ocean, glaciation and climate stages rather than each solving it again —
  the comment on `ClimateStage.zonalClimate` explains why it is solved rather than cached, and that
  reasoning is right about staleness and wrong about the cost in a browser. And the spin-up is
  longer than it needs: twenty years leaves a residual of 0.0001 C where the coupled column's own
  memory is about three years, so twelve would leave 0.002 and save two fifths of the time. Both
  move every number in every world, so neither belongs in a merge. 2026-09-13, W1.
- **Half the land is tundra, and it is the hypsometry rather than the climate.** Over seeds
  7/42/1234/99 at 512, tundra takes 55/43/47/42% of the ice-free land, pooled 47%, against Earth's
  6% (Olson et al. 2001: 8.1 of about 135 million km² ice-free). Boreal forest is 7.8% against
  Earth's 11%, which is right, and the zonal temperatures the same worlds are built on sit within a
  degree or two of the reanalysis at every latitude from the equator to 70° — so the belts are in
  the right places and the tree line is not. What puts them there is the ground: M1 measured this
  map's land standing 1200–1700 m above its own sea against Earth's 840, and a lapse rate of
  6 °C/km takes three to five degrees off nearly every land cell. `ColdBiomeShareTest` prints both
  shares per seed and pooled and asserts only the boreal one, because no factor a guard could state
  would both accept 47% and mean anything. S2's hypsometry is where this is settled.
  2026-09-13, W1.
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
- **The marine air swings a third too far, and the mixed layer has one depth all year.** W1's third
  pass gave each sea band an air column over a fifty-metre slab, coupled by a bulk surface flux of
  25 W/m2/K, and the water's own year came right: 6.9 C from warmest month to coldest at 50-60
  degrees against Earth's 5-8. The air over it did not quite. It swings 13.0 C where Earth's
  zonal-mean marine air swings 8-11, and the reason is structural rather than a constant: with a
  bulk coefficient of 25 against the slab's own inertia the air can only hand the water about half
  its amplitude, so the excess has nowhere to go but the air. Earth's air-sea difference over the
  open ocean is about a degree all year, which is a coupling nearer 100 W/m2/K than 25 — the surface
  flux is mostly radiative and evaporative and only weakly proportional to the temperature
  difference, which a bulk formula linearised about one wind speed cannot say. The other half of it
  is the fixed depth: a mixed layer that shoals to 25 m in summer and deepens past 200 in winter
  damps the winter far more than the summer, and a single depth cannot. Both belong to whoever next
  opens the ocean's side of the energy balance; neither is worth a fitted fudge. 2026-09-13, W1.
- **The mid-latitude ocean is a degree or two cold and the pole two or three warm.** W1's third pass
  split the diffusivity into a Hadley cosine-squared and a storm-track Gaussian at 50 degrees, which
  moved the 45-60 band from 3-4 C below the reanalysis to within 1-2 and put the pole at -15.6
  against a nominal -20 and an ice edge at 60.4 N against Earth's 60. What is left is small and
  consistent: 11.2 C at 45 against about 12.5, 8.3 at 50 against 10, 5.0 at 55 against 7.5, and
  -13.1/-12.7 over land and sea at 80 against -15/-16. The shape between the storm track and the
  pole is the part still being carried by one Gaussian and one floor, and a transport read off the
  observed eddy flux rather than fitted to five latitudes would settle it. 2026-09-13, W1.
- **A band has no internal geography.** `EnergyBalance` gives each latitude a land column and a sea
  column but nothing tells it that a band's land is an island in its sea, so a band that is one per
  cent island carries a fully continental land column. The map is saved from that by the marine
  blend — an island is entirely within reach of water and takes the sea column's year — but a large
  island in a wide ocean is a case where the two disagree, and a within-band exchange scaled by how
  broken up the band's land is would close it.
- **Nothing falls at the pole, so the ice edge there is a threshold cutting a field two to three orders of magnitude too small.** With `BoxBlur`'s arithmetic repaired (X1b) the frozen mask on 969495 at 2048 still flips 209 times over rows 1975-1995 and columns 0-299, and the reason is no longer rounding: the provisional accumulation over that strip is **0.005 to 0.16 mm of water a year**, against the 21-23 mm measured at Vostok and Dome A that `SnowBalance` cites as the driest accumulation on Earth that sustains a sheet: 130 to 4,600 times under, the strip's top against Vostok's bottom and its bottom against Vostok's top. `SMALLEST_MEANINGFUL_BALANCE_MM` is 0.01 mm, so it falls *inside* that distribution instead of under it, and which polar cell carries ice is decided by a hundredth of a millimetre either way. Raising the floor would be fitting a threshold to a field that is wrong, so it was not touched. Where to look: the march's cold cap floors a parcel at `MIN_COLD_CAP` 0.15 of saturation and the polar band factor multiplies the rain rate, and between them a polar land cell records a rain of order 0.1 mm a year where the raw cold-half march delivers 0 to 5.7e-13 mm, which is nothing — a half-year that rains nothing at all over a continent is the thing to explain first. Beside it, the `TODO` entry above on the march's water conservation, whose cold-cap leak is in the same expression. Whoever opens it should re-measure the strip with `X1b`'s own table (the field-by-field median-crossing count over rows 1975-1995) and the ice share of land on the six audited seeds, which is 7.6% pooled at 512 against Earth's 10.1%. 2026-09-22, X1b.
- **The polar ice's surface is one circular profile per notch in its margin, and the notches are one cell wide.** Measured for X1a on the same strip of 969495 at 2048 after X1b's repair: 9,706 frozen cells are governed by **542 distinct margin sources**, one per eighteen cells, 27% of east-west ice pairs are governed by different sources, and 2,632 pairs carry a surface step over 50 m. On the governing-source overlay and the envelope's surface, the envelope is doing exactly what I3 built it to do — a lower envelope of profiles, creasing at ice divides rather than stepping — but on a margin fringed with one- and two-cell teeth every tooth is a separate profile origin, so the surface reads as a rank of semicircular fans rather than as a sheet, which is the "row of semicircular shapes" in the original report. X1b did not touch the envelope: repairing the blur took the sources from 758 to 542 and the 50 m steps from 3,818 to 2,632 and left the arcs. Whether the answer is a margin that is a body rather than a fringe (X1a's occupancy mask), a minimum body size before a frozen cell seeds a margin, or a profile whose datum is smoothed along the margin, is X1a's to decide and to guard. The nearest-margin distance and the raw `bed + thickness` were not overlaid, so that each arc's radius is its source's margin distance is inferred, not measured. 2026-09-22, X1b.
