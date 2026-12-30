# Cartogenesis work queue

**TODO** | [KNOWN_FAILURES](KNOWN_FAILURES.md) | [RESEARCH](RESEARCH.md) | [CHANGE_HISTORY](CHANGE_HISTORY.md)

Start with the seven tasks below. The order reflects downstream impact and which checks can catch regressions. The full notes follow the checklist.

| Priority | Task | How to verify |
| --- | --- | --- |
| 1 | [Restore nightly audit coverage](#note-19) | Measure peak heap and free disk, then complete a 2,048-row run within the job limits. |
| 2 | [Refresh the geometry baseline](#note-45) | Inspect the recorded differences by layer before accepting new expectations. |
| 3 | [Restore the effective exposure window on load](#note-65) | Round-trip seed 99 with a 20 Myr history and a 40 Myr window. Compare an erosion edit against fresh generation. |
| 4 | [Separate historical carving from present ice](#note-182) | Compare present sheet area and thickness on the recorded seeds while retaining historical troughs. |
| 5 | [Correct sediment transport across grids](#note-190) | Compare trunk load, capacity and deposition on seeds 42 and 7 at 256, 512 and 1,024 rows. |
| 6 | [Stabilize ice dome iteration](#note-77) | Check cold bodies against a converged reference and detect alternating heights. |
| 7 | [Surface convergence notices](#note-87) | Force an unsettled run and check what the desktop shows before and after reopening. |

For new work, record the observed problem, the next action and a check that would settle it. Link measurements and closed decisions to the companion documents.

## Sections

- [First priority](#first-priority)
- [Generation and geography](#generation-and-geography)
- [Tests and acceleration](#tests-and-acceleration)
- [Desktop and cartography](#desktop-and-cartography)

Each original note has an anchor based on its first line in `docs/TODO.md` at `a400f86f`. Search the Markdown source for `note-182`, for example, to locate the note that began on line 182.

## First priority

<a id="note-19"></a>

- **The nightly's generator job does not finish (read from the runs, not fixed).** Every run of
  `.github/workflows/nightly.yml` read, from 2026-10-05 to 2026-12-04, cancelled the generator's
  audit job at its 300 minutes; the desktop's job finished on 2026-10-05 (151 min) and 2026-10-11
  (133 min) and has reached its 180 unfinished in every run read since 2026-10-19. Two causes are in
  the logs. The first is the same worlds made again, which the audit classes now ask the world
  cache for where they ask for the same settings. Where the cache holds every world the tier stores,
  in the generator's tier an estimated 55 generations at 2,048 rows become about 28, and in the
  desktop's 16 become 6 (estimates from reading the classes, not measured). The generator's tier
  stores about 24 GB, and its job caps the cache at the runner's free disk less 6 GB, so all of
  that saving needs about 30 GB free, which has not been read from a runner; with less, the
  author's worlds are deleted first and the saving depends on the order the classes run in. The
  second is not touched: under the
  8 GB heap `:worldgen`'s build script gives its test tasks, cases that make a 2,048-row world ran
  out of memory on the runner, each after minutes of work (`BayHeadDeltaAuditTest`,
  `ChannelInitiationCostTest`, `ClimateFedErosionMeasurementTest`, `CoastVarietyAuditTest` and
  `CoastalSpacingAuditTest`'s three cases on 2026-11-20 and 2026-12-04, and on 2026-11-20
  `EarthLikenessAuditTest`, `FlatCourseAuditTest`'s two and `GlaciationAuditTest`'s two besides).
  `renderSiteImagery` gives the site's two worlds of 2,048 rows 11 GB for the reason its comment
  states, the two-layer climate and the atmosphere's second solve, so 8 GB is likely short for a
  whole generation at 2,048 rows now; until a first generation fits, the cache has nothing to hand
  on. What would settle it: the heap one generation at 2,048 rows peaks at on the runner, the
  runner's free disk, and the tier split across jobs if it still runs past 300 minutes once its
  worlds are made once. Of the drawing job's eleven scheduled runs from 2026-11-23 to 2026-12-04,
  three were cancelled at the 60 min it then had, so its length is not known; the other eight
  finished, failing, in 45 to 58 min. It now has 120, twice the longest that finished, not shown
  to be enough. 2026-12-18.

<a id="note-45"></a>

- **The 2,048-column geometry table is stale (P1d; re-record it before the audit tier is read).**
  P1d re-recorded the 512 census only. The census at 2048 now reads 46 layers, so
  `GeometryGuardAuditTest` will find the seasonal views' and the satellite's clauses unlisted, every
  bar set at the larger family's z, and bearing counts past their bars that it called too small to
  measure before. Re-record with `./gradlew :cartography:audit --tests "*GeometryGuardAuditTest"
  -Precord --no-daemon`, then `./gradlew :worldgen:applyPinRecords --no-daemon`, and read the
  diff of `GeometryExpectations.at2048` by hand: record mode writes a new violation only where its
  layer and detector name a finding. 2026-12-18, P1d.

<a id="note-65"></a>

- **An opened save restores the belts' exposure window without the clamp generation applies (P1e,
  recorded; not fixed).** The tectonic history holds the window to its own length,
  `tectonics.exposureWindowMyr.coerceIn(0.0, historyLengthMyr)`, and that is what
  `PlateResult.exposureWindowMyr` carries; `WorldSections.assemble` rebuilds the field from the
  settings as they stand, with no clamp, since the save writes no such field. The two agree wherever
  the window lies inside the history, which is every world the interface can make (40 against 200,
  neither a control), so no save in use is wrong. They part on settings made in code: seed 99 at 128
  rows with a history of 20 Myr generates a window of 20 and opens with 40, which
  `SaveCarriesEveryFieldTest` reports as `world.plates.exposureWindowMyr` when it is pointed at that
  world, and erosion re-run from the opened plates would replay the belts over a window the history
  never booked. What settles it is one function both sides call for the clamp, which changes no
  byte of the format, or the field written with the lists, which bumps it. 2026-12-18, P1e.

<a id="note-182"></a>

- **The ice age's sheet is left standing on today's map (the 2026-12-18 audit, measured).**
  `ClimateStage.provisionalSnowBalance` cools the world by `glacialMaximumC` by default;
  `GlaciationStage` builds `frozen` from that balance and `sheet` from `frozen`, carves with it
  (intended) and then adds the sheet's thickness to the elevation every later stage reads and its
  weight to the flexure, so today's map carries the glacial maximum's domes. Measured on seeds 42,
  99, 7 and 1234 at 256 rows and 42 and 7 at 512, shares of land by area: the standing dome covers 1.9
  to 3.3 times the area today's climate would build, half to two-thirds of it on ground today's
  climate leaves free of ice, at a mean of 0.8 to 1.6 km. 2026-12-18.

<a id="note-190"></a>

- **A trunk river's load against its transport capacity depends on the grid (the 2026-12-18 audit,
  measured).** In `HydraulicErosion` the load a river carries is a sum of per-cell cut depths, which
  grows with the number of cells upstream, while `capacity` is written to be grid-independent. On seeds
  42 and 7, the geometric mean of load over capacity on trunk rivers (cells draining at least a
  thousandth of the land) is about 1 at 256 rows, 5 to 6 at 512 and 13 to 18 at 1,024, so at the
  application's grid the capacity decides almost nothing on a trunk and where it deposits is set by the
  headroom rule and `grade`. Over the twelve rounds total deposition per land cell falls about a quarter
  per doubling (10.3, 7.8, 5.6 m on seed 42) and the rock incised per land cell 13 to 19% per doubling
  (1,692, 1,368, 1,117 m), against the comment that a finer grid cuts the same valleys. 2026-12-18.

<a id="note-77"></a>

- **The ice dome's height is six passes of an iteration that does not always settle in six (P1f, reported
  now; fixing it moves worlds).** `IceSheet.dome` runs `DOME_PASSES` passes with no test, and since P1f
  the stage says when a dome's last pass still moved it by 2% or more. No standard world's does: the
  farthest read is 1.76%, on seed 42 at 128 rows. But the last pass understates what is left, the
  iteration alone leaves a large cold body 9 to 40% short of the height 400 passes give it while its
  sixth pass moves it by 3 to 5%, and at surfaces near -70 C it alternates between two heights and
  never settles (the figures are in `docs/DESIGN_LEDGER.md`, P1f). What would settle it is a test in
  place of the count, and a damped or bracketed step where the plain one cycles; either changes the
  ice of any world whose domes are not yet at their fixed point, so it belongs to a chunk that
  re-records the pins. 2026-12-18, P1f.

<a id="note-87"></a>

- **A generation's notices reach the process's output and nothing else (P1f).** The interface hands
  the engine no `GenerationNotices`, so an unsettled loop is a printed line a reader of the application
  never sees; and a save does not carry them, so a world opened again says nothing. Separately, a
  device's ocean solve that fails the processor's check is solved again on the processor with no
  line at all (`OceanStage.generate`), where the moisture march's same fallback prints one
  (`ClimateStage`). 2026-12-18, P1f.

## Generation and geography

<a id="note-112"></a>

- **The ice is routed on the flat grid (P5J, for the ground metric's phase).** Seed 17's dome stands at
  86 north on phase 5's worlds, and its sheet flows 48.5% outward at 88.6 degrees off radial, an
  indifferent bearing's figures, where 468a0245's, farther from the pole, read 96.6% at 34.7
  (`IceSheetTest`). The ice's receivers are chosen by the grid's own steps, on which every column is as
  wide as at the equator. Domes at a pole itself read outward, every way being down the rows. Read on the
  sphere the flow is 60% at 80 degrees, so the routing and not only the reading has to change. 2026-12-25.

<a id="note-152"></a>

- **Separate pockets of one flood are separate basins (P5C, measured; not fixed).** One can stay
  closed while its sibling overflows, so water leaves a closed basin through the sibling's outlet
  (seed 987811 at 1,024 rows). Joining them changes the design of the lake balance. 2026-12-25.

<a id="note-155"></a>

- **A realm with no cells is skipped, not reported (P5E, read; not fixed).** `NationStage.describe`
  drops a realm with no cells and `CultureStage` a people with no settled area; either would part a
  list's position from its id, which the atlas, the renderer and a save's overrides rely on, and
  `checkRealmIds` checks only that ids are in range. It looks out of reach now, since every realm
  kept holds at least `SMALLEST_REALM_KM2`. A check that every realm id has a cell would turn that
  belief into an assertion. 2026-12-25.

<a id="note-3125"></a>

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

<a id="note-2111"></a>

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

<a id="note-953"></a>

- **The lakes and wetlands give nothing back to the air (W2d, noted, not measured).** The march's
  ground return is each cell's own Budyko share of its own rain; the runoff that reaches a lake, a
  floodplain or an endorheic basin and evaporates there (`LakeWaterBalance`'s open-water loss) never
  enters the march, so the water of an inland sea leaves the climate's budget. On Earth the curve on
  each half-degree cell's own rain already gives Rodell's land share, so the term is a few percent of
  the land's return there; on these worlds, whose rain is twice as concentrated on the windward
  ranges and whose lakes stand over the Caspian's share, it may be more. Measure the lakes' and
  playas' open-water loss against the land's return before deciding whether the climate should read
  the rivers. 2026-10-17, W2d.

<a id="note-1435"></a>

- **The ocean's stress reads no latent heat (A1-6c).** The ocean's rounds solve the dry atmosphere
  over the anomaly, so the sea's warmth reaches its own wind only through the shallow heating: the
  warm pool's convection, the monsoons' and the ITCZ's latent heat, which on Earth make the Walker
  cell and most of the trades' east-west structure, do not. Closing that loop means a climate run
  inside the ocean's rounds, 17 to 20 s a world at 1,024 rows. 2026-10-12, A1-6c.

<a id="note-3138"></a>

- **The flexure's continuation past a pole is a plain mirror, not the far side of the world.**
  `Isostasy.Flexure` pads the load out to twice the map's height by reflecting it about each polar
  row, which stops the two poles bending each other and gives a pole the zero slope it must have.
  The exact continuation is a reflection in y *together with* a shift of half the map in x, because
  this world is 12,000 km round and 6,000 from pole to pole, so a meridian is a closed loop and what
  lies past the north pole is the far side of the world. The two differ only for a load at a pole
  that is not zonal, which a polar ice cap very nearly is. The same entry covers what the padding
  costs: the transform pair now runs on a grid twice as tall, which is 2.2 times the arithmetic and
  twice the buffers (134 MB at 2048, 537 at 4096). Both could be taken back at once — the mirrored
  field is even, so the y transform is a cosine transform and could run at the map's own height —
  but that is a real piece of numerical work and the flexure is already a G-track candidate at 4096.
  2026-09-14, S2b.

<a id="note-1887"></a>

- **The sheet's streamlines are a count of cells (K1).** `GlaciationStage.STREAMLINE_CELLS`, six
  cells of flow line, is 141 km on the 512 by 512 grid's 23.4 km cells and 35 km on the 5.9 km cells
  of 1,024 rows, against hummocks 154 km long, so the drumlins' elongation falls as the grid is
  refined. Restating it on the ground moves every glaciated world. 2026-10-05, K1.

<a id="note-172"></a>

- **Crust that escapes at a collision carries no terrane (P5A, read; its effect not measured).**
  `TectonicHistory` turns floor samples continental where crust escapes onto the ocean floor and leaves
  their terrane at -1, where arcs and stretched margins are given one. `PlateStage.terraneBoundaryKm`
  takes such a cell for neither side of a boundary, so no weak zone is drawn along its edges, which lie
  in collision zones, where weak zones belong. 2026-12-25.

## Tests and acceleration

<a id="note-106"></a>

- **Two controls show less than they did on phase 5's worlds (P5J).** `BoundaryPairTest`'s wide cones
  raise 4.46% of the ocean floor, short of the tenth that would read as a plateau, and the clearance
  bar the control used to fail is one the chains fail too, so neither bar is shown to tell a chain from
  a plateau. `RiftSillGeometryTest`'s seed, 13 since phase 5, has too few level lines along the
  grid's bearings for the bearing count to read either way, where seed 29's east-west rifts were a
  recorded violation of it (P1d). Each wants a world chosen for what it has to show. 2026-12-25.

<a id="note-118"></a>

- **The dry basin's sample (P5J).** `LakeWaterBalanceTest` takes seed 1's largest basin under 300 mm of
  rain; on phase 5's worlds that is 542 cells at 64 south with 725,000 mm-cells of runoff a year from
  its catchment against the 272,000 its open water would lose, so it overflows as it should. The balance
  does close others there (151 cells supplied 21,000 against 49,000). A sample chosen by its budget
  would show what the case is for. 2026-12-25.

<a id="note-1942"></a>

- **`--gpu-check` probes the erosion sweeps and the export raster only.** The ocean's and the ice
  sheet's shaders compile on the same context and are not reported; a driver that takes one and
  refuses another would be seen only as a world drawn on the processor.

<a id="note-410"></a>

- **Hovius's outlet spacing is not yet an instrument (TH1-2).** The brief asks the transverse
  valleys' spacing against Hovius's ratio of a range's half-width to its outlets' spacing, 1.91 to
  2.23 over eleven orogens (Hovius 1996, as Talling et al. 1997 give it), treated statistically. At
  1,024 rows a range's half-width of about 170 km spaces its outlets some 80 km apart, four cells; an
  instrument needs the range front on each flank and the outlets of the basins that reach the main
  divide crossing it. The chained lakes inside ranges the design saw are counted in the TH1-2 report,
  not guarded. 2026-10-24, TH1-2.

<a id="note-1251"></a>

- **Earth's land rain by ten-degree band was not read (W2b).** `WaterColumnEarthTest` holds the land
  within 40 degrees to GPCP version 2.3's 2.81 mm a day (Adler and others 2018, Table 4) and prints
  the ten-degree bands beside it: the land-only zonal means are drawn in the papers read, not
  tabulated, and the gridded monthly product would have to be read to hold each band. Nor were the
  atmosphere's water over land and over sea read from a climatology; the planet's 24.7 mm is the only
  figure held. 2026-10-16, W2b.

<a id="note-2151"></a>

- **The river crowding lattice is a square grid, and CONVENTIONS rule 13 has not measured it.** The
  selection's first pass takes one candidate per square of a lattice laid out in ground kilometres
  (`RiverSelection.crowdingPitchKilometres`). It draws no shape - it decides which traced courses
  are inked, and every course keeps its own traced line - but it is a fixed-block operator of the
  kind rule 13 names, and it could in principle space the drawn mouths at the lattice's pitch along
  the rows and columns. Nothing has looked. What would settle it: add the drawn river mouths to the
  geometry guard (spacing by bearing, the nearest-neighbour distances of drawn mouths against the
  same count drawn from the traced set at random), and if the lattice shows, replace it with an
  isotropic spacing rule such as a minimum ground distance between drawn mouths. 2026-09-23, X1c.

<a id="note-2696"></a>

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

<a id="note-2706"></a>

- **Four worlds are not a sample for an outlet's depth.** I3 turned `IceSheetTest`'s fjord clause
  into a finding with a floor at 0.9 of Sognefjord, because the deepest outlet over the four
  audited worlds now asks 1,255 m against the 1,308 the bar is, 0.96 of it. Sognefjord is a
  measurement of Earth and did not move; what moved is the ice, for two reasons that are both
  corrections. The question the clause is really asking — can a sheet of this kind deliver enough
  ice to an outlet to cut a fjord — wants more worlds rather than a lower bar, and the pooled
  maximum over four is a statistic with one observation in it. 2026-09-21, I3.

<a id="note-3568"></a>

- **`EarthLikeness.strahlerStreamOrders` still walks the height order.** R1 moved the
  longest-flow-path walk onto `FlowRouting.drainageOrder` after the height order was shown to lose
  length on long paths — the drawn courses read 1.10 to 1.30 of the watercourse they lie on at 2048,
  which cannot happen. Strahler's ordering has the same shape of walk over the same tree and the
  same exposure, and it was left alone because Horton's ratios are asserted and passing and a chunk
  should not move a green bar in passing. What it would cost is one sort; what it might move is the
  bifurcation ratio, which would then want its own measurement of before and after. 2026-09-21, R1.

<a id="note-4113"></a>

- **The resolution-consistency guard no longer has a statistical form.** It began as mean slope
  away from plate boundaries; erosion invalidated that, and reintroducing the bug it was written
  for showed it no longer caught it. Measuring belt reach directly does not work either, because a
  256 grid and a 512 grid genuinely are different worlds once erosion shapes them. `PipelineTest`
  now reports the figure instead, and `ResolutionScalingTest` pins the contract that actually
  matters. A metric that discriminates the real bug would still be worth having.

## Desktop and cartography

<a id="note-1919"></a>

- **The desktop's Copy link opens a different world (G1).** File ▸ Copy link to this world writes
  an address for `cartogenesis.com/app/`, which is now the frozen browser preview: it makes the
  linked seed and settings with the generator as it stood at 8198db27, so the world it opens is not
  the one the link was copied from, and the size in the link is honored up to the preview's 1,024.
  The site's seed reel and its band caption link there too, beside pictures the current engine
  drew; the page now says the preview's generator is older. Decide whether the desktop should stop
  offering the command, say what the link opens, or point it somewhere that makes today's world.

<a id="note-4131"></a>

- **Territory editing on the map.** Not started. `WorldOverrides.territory`, a map of cell to
  realm that a save carried and nothing wrote, applied or drew, left with save format 29; the
  feature needs the override again, a gesture to reassign a cell, the drawing of it, and realm
  statistics that recompute after an edit.

<a id="note-4170"></a>

- **The graticule's figures are ink on the sheet, so at fit they shrink with it.** Found by F14.
  Everything an export needs is on the sheet — the grid, the figures, the scale bar — which is the
  right answer for a printed chart and means that on screen at whole-world scale a 2048 sheet's
  eleven-pixel figures come down to five. That is what a printed map does too, and the reader zooms;
  but a live view could draw the figures in screen space at a constant size instead. It would need
  the graticule's geometry projected into the pane by the front end and a second drawing site for
  the numerals, which is exactly the divergence `MapImage`'s one Skia path exists to avoid, so it
  waits for a reason better than tidiness.

<a id="note-4178"></a>

- **The overlay is baked into the sheet, so zooming past 1:1 magnifies the ink with the raster.**
  Also F14. The traced coast is a line rather than a staircase at every zoom, which is the win; but
  it is a line drawn at the sheet's resolution, so at four times zoom it is a soft two-pixel line
  rather than a crisp one. Drawing the overlay in screen space over the scaled raster would fix it
  and is the same second-drawing-site problem as above. A cheaper half-measure, if it is ever worth
  it: re-raster at the zoomed resolution over the visible window only.

<a id="note-4184"></a>

- **The traced coast does not wrap the east-west seam.** F14 traces on the grid as a sheet, so a
  landmass crossing longitude 180 has its outline stopped at the two edge columns rather than
  carried round. The raster's own coastline pass does wrap, so the difference is one column of
  pixels at each edge and nothing has been seen of it; a wrapping tracer would have to split every
  ring that crosses the seam for drawing anyway. `RiverSegment` already carries the split-at-the-seam
  trick if someone wants to copy it.

<a id="note-4190"></a>

- **The scale bar is drawn on every picture export.** F14 puts it on anything that goes through
  `Exporter.export` or the web's equivalent, because a PNG has no legend beside it. Nobody has asked
  for a way to turn it off; if someone wants a clean plate, it wants a switch beside the format
  chips rather than a Cartography mark, since it is a property of the export and not of the map.

<a id="note-4151"></a>

- **The colour-blind style draws a coastal desert dark olive.** Its ramp starts at #2B2E1C, whose
  green channel is three of 255 above its red, so a desert at the shoreline is the one place on any
  style where sand reads as vegetation — and it must, because that ramp is ordered by lightness and
  cannot spend any of it on climate without breaking the promise it exists for. Measured at F13:
  45% of the desert cells of seed 234475, which is the same 45% it was before the chunk. Fixing it
  properly means a second ordered ramp for arid ground whose stops are also 8.00 CIEDE2000 apart
  from each other under both deficiencies, which is a palette exercise rather than a rendering one.

<a id="note-858"></a>

- **Volcanic ground is not told apart in the satellite style (S1 Satellite look).** The world keeps
  no volcanic field; the nearest boundary's class (`nearestBoundaryClass`) is a nearest-boundary
  partition whose class lines would cut across a belt, so dark volcanic ground is drawn only where
  an active belt stands high or the ground is steep. A field of the arcs' and hotspots' own
  volcanoes would let it be drawn. 2026-10-13, S1 Satellite look.

<a id="note-1926"></a>

- **The browser-only wording the interface still carries (G1).** G1 removed the browser module
  and the Wasm targets and kept, on purpose, what a revival would restore onto
  (docs/WEB_VERSION.md): the `Platform` members a browser implements (`openedAt`, `worldLinkBase`,
  `BROWSER_TAB`), the `expect` declarations, the suspending accelerator seams, and the data export's
  one-zip path. Those stay. What could go is wording: the compact arrangement's phone sentences,
  `FakePlatform`'s browser defaults (512 rows) where a test does not need them, and KDoc that speaks
  of the browser as a current front end.

<a id="note-1939"></a>

- **`:desktop`'s comments on heap and export sizes (G1).** `desktop/build.gradle.kts` says exports
  at 4,096 and beyond are the point of the module, and the packaged application's
  `MaxRAMPercentage` comment reasons from 4,096 and 8,192 exports; neither is offered now.

<a id="note-2542"></a>

- **The acceleration switch's sentence does not name the rain (W2g).** `Platform.acceleratedWork`
  lists erosion, the currents, the ice sheet and the export raster, which run "many times faster"
  on the card; the rain runs on it too since W2g, about two to three times faster a lap, which
  "many times" would overstate. The sentence was left alone rather than made to claim it.
  2026-10-18, W2g.

<a id="note-1896"></a>

- **`RiverConfig.shortestDrawnCourseKm`'s print scale is the 12,000 km world's (K1).** Its KDoc
  reasons from a whole world printed at about one to forty million, which is a sheet 30 cm wide for
  the 12,000 km world and a meter for Earth's; the 100 km it sets is a length on the ground, so on a
  larger planet the shortest drawn course is a smaller part of the sheet. Whether it should follow
  the sheet or the ground is the same question as the pens'. 2026-10-05, K1.

<a id="note-1901"></a>

- **The relay crest's KDoc gives its wavelength as 100 km; the constant is 200 (K1).**
  `PlateStage.RELAY_CREST_WAVELENGTH_KM` is 200.0, the lattice's cell on the ground, and the KDoc
  above it says "its longest wavelength, 100 km, and its octaves, two, down to 50 km". One of the
  two is a misreading of a Perlin lattice's cell as its wavelength; K1 kept the 200 km lattice
  bit for bit. 2026-10-05, K1.
