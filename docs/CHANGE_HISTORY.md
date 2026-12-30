# Change history and superseded work

[TODO](TODO.md) | [KNOWN_FAILURES](KNOWN_FAILURES.md) | [RESEARCH](RESEARCH.md) | **CHANGE_HISTORY**

This archive keeps the original completion notes, reversals and earlier designs. An experiment recorded here may still contain useful unfinished work. Check the dated outcome before reusing its assumptions.

## Sections

- [Previously marked done](#previously-marked-done)
- [Closures and reopened cases](#closures-and-reopened-cases)
- [Earlier designs and experiments](#earlier-designs-and-experiments)

Each original note has an anchor based on its first line in `docs/TODO.md` at `a400f86f`. Search the Markdown source for `note-182`, for example, to locate the note that began on line 182.

## Previously marked done

<a id="note-3578"></a>

- **A lake's outflow could be discarded as a headwater stub** (2026-09-21, R1) — the course from a
  head fed only by a lake's open water was measured against `RiverConfig.minLengthCells`' eight, and
  an outflow within a few cells of its trunk was dropped with the scratchy headwater scratches the
  rule existed to suppress. Both halves of that are gone: the length rule is a hundred kilometres of
  ground rather than eight cells, and a cell below a lake outlet carries the whole lake's
  runoff-weighted catchment, which clears the channel-head threshold by orders of magnitude. What is
  left of the old note is that the criterion is still about the water and not about where it came
  from; `RiverCourseTest`'s `gaps` clause counts what is left.

<a id="note-3587"></a>

- **`RiverConfig.maxRivers` was a count of courses, so the drawn network thinned on a finer grid**
  (2026-09-21, R1) — four hundred courses at 512 and four hundred at 2048 over sixteen times the
  cells, so the map drew a smaller share of its own network the further in it was generated: 0.484
  of the watercourses it stood for at 512 against 0.408 to 0.506 at 2048. The cap is gone rather
  than re-expressed as an area, because what it was for — keeping a wet world from becoming a
  thicket — is the renderer's job and the renderer already does it by Töpfer and Pillewizer's root
  law. `minLengthCells` went with it, replaced by `shortestDrawnCourseKm`.

<a id="note-3595"></a>

- **Hack's exponent fell by nine hundredths between 512 and 2048, because the channel network was
  thresholded in cells and not in ground** (2026-09-21, R1) — T3 measured it and named R1; R1 made
  both ends of the fit areas of ground (`EarthLikeness.CHANNEL_SUPPORT_KM2` and
  `SMALLEST_HACK_CATCHMENT_KM2`) and moved the fit onto the network the generator itself initiates.
  The exponent is a clause again in `EarthLikeness.complaints`. The cure T3 declined — making the
  support area an area — turned out not to move Horton's ratios out of Horton's band, which is why
  it could be taken here: the same pair of thresholds read as ground gives 4.52 to 4.69 at the
  finer of them.

<a id="note-3604"></a>

- **The generator's ocean was nearly all shallow** (2026-09-13, S2) — the oceanic hypsometric mode
  sat at about -390 m against Earth's -3,700, because the height field was renormalised to its own
  extremes and the shoreline was its 62nd percentile, so most water cells sat just below the
  waterline with a long tail to a few trenches. Two crusts of different density floating at two
  levels is what makes Earth's floor bimodal, and S2 models it: the mode is now at -3,233 to -4,229
  m over the five standard worlds, the curve has a trough between its two modes holding 0.086 to
  0.158 of the smaller one against Earth's 0.17, and both clauses are asserted in
  `EarthLikenessTest` where they were findings. What the same change did *not* fix is the shelf
  plateau, which is still 1,000 m and is now its own entry above.

<a id="note-3614"></a>

- **The generator's ocean is nearly all shallow.** With the sea's own depth declared, the
  Earth-likeness suite reads the oceanic mode at about -390 m against Earth's -3,700: the height
  field is roughly normal and the shoreline is its 62nd percentile, so most water cells sit just
  below the waterline with a long tail down to a few trenches. Earth's floor is bimodal because two
  crusts of different density float at two levels, which is an isostatic fact and is S2's. The same
  cause puts the continental shelf at 1,000 m against Earth's 130. 2026-09-13, S1.

<a id="note-3620"></a>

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

<a id="note-3633"></a>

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

<a id="note-3669"></a>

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

<a id="note-3682"></a>

- **A drawn river begins at its biggest headwater, not at its farthest** (2026-09-12, F15) — M1's
  finding, fixed in the tracing as it suggested: `RiverStage.traceRivers` now ranks channel heads by
  the length of the watercourse below them rather than by the flow at them, so the first course
  traced out of a catchment is that catchment's longest and every other branch is a tributary of it.
  Coverage of the watercourse each course stands for, over seeds 7/42/1234/99 at 512: **1.000**
  (worst 1.000 per seed) against 0.780 for the biggest-headwater order measured on the same worlds.
  M1's open entry, written on `main`, was struck when this merged there.

<a id="note-3690"></a>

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

<a id="note-3701"></a>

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

<a id="note-3714"></a>

- **A lacustrine fan's floor is charged per cell** (2026-09-12, E6) — fixed as E5 had written it and
  reverted it: the floor is a fraction of the fan's rim, identical at 512 and held at every other
  grid. It surfaced as B4's resolution contract, where the drainage's lake area per unit of map was
  growing 2.38x between 512 and 1024; with the fan fixed it is 1.91x.

<a id="note-3719"></a>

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

<a id="note-3730"></a>

- **Channels pond into thin grid-bearing lakes** (2026-09-12, H5b) — the incision is now a pass of
  its own, walking the D8 tree from the outlets upstream so a cell's receiver is already final when
  the cell is cut, and refusing the part of the cut that would take it below: Braun and Willett's
  `z_i' >= z_r'`. The cap it replaces was written in shoreline-relative units and spent on the
  height field, so it had been letting a well-fed channel cell be cut by about twice the height it
  stood above its own receiver, every round. Census over the twelve rounds at 512: the incision made
  6383 / 10 / 5 such holes on 718106 / 42 / 7 and now makes none; the channel cells the map draws as
  standing water fall 1627 → 780, 106 → 54 and 323 → 265; the comb share at 1024 goes 2.4/4.9/2.6%
  to 2.2/4.4/1.7% and its bar 5% → 4.5%. The residual is the alluvial-dam item above.

<a id="note-3739"></a>

- **Over-large filled basins, the drowned kind** (2026-09-12, H5b) — `SeaConfig.postCutOutlet` runs
  the breach again on the far side of the cut, over the basins the enclosure rule made, with the
  base-level limit lifted (the water behind one of these sills stands below the sea) and the cut
  continued back across the lake bed, which is the other half of a sill once the target goes below
  the old water surface. A basin whose outflow can take its sill to the waterline becomes an arm of
  the sea; one whose cannot keeps a lake below sea level, which is the Caspian. Largest drowned
  basin at 512 as a share of land: 718106 1.13% → 0.26%, 99 0.61% → 0.07%, 43 unmoved at 0.16%
  because its outflow cannot cut its sill. Asserted against the Caspian's 0.249% of land in
  `OutletIncisionTest`, `OutletResolutionTest` and `SeaLevelHistoryAuditTest`.

<a id="note-3748"></a>

- **`LakesConfig.minCells` scales as an area** (2026-09-12, H5) — twelve cells at 512, 48 at
  1024, 192 at 2048, the same piece of ground at every grid; the 2048 sprinkle of ponds that 512
  never had is gone, and `OutletResolutionTest` holds at 512/1024/2048 on both of the author's
  seeds.

<a id="note-3753"></a>

- **Lakes** (2026-08-23) — basins the flood had to raise are now standing water, with rivers
  running in and one leaving at the outlet. Took uphill-looking river segments from 13-20% down to
  12-14%; what is left is shallow filled ground below the lake depth threshold.

<a id="note-3756"></a>

- **Straight plate-edge cliffs** (2026-08-23) — the resolution picker in both UIs changed the grid
  with a plain `copy(width = ...)`, bypassing `atResolution`, so every setting measured in cells
  stayed at its 512 value. At the desktop default of 1024 that made mountain belts half their
  proper width and the plate-base blur half its radius, surfacing plate edges as ruler-straight
  cliffs. Both UIs now go through `atResolution`, whose contract `ResolutionScalingTest` pins.
  Mountain belts also got a flat-crested profile instead of a knife edge, a width that swells and
  pinches along their length, and deeper along-strike sag so a long belt breaks into massifs.

<a id="note-3763"></a>

- **GPU acceleration** (2026-08-23) — erosion runs on the graphics card behind an opt-in toggle,
  through a single `ErosionAccelerator` seam so the engine still knows nothing about hardware. 55x
  on an RTX 3070 Ti. The terrain differs from the CPU's by about six parts in a million, which
  changed no coastline cell, river or border on the seed tested — but a guarantee is not an
  observation, so a GPU world saves its terrain rather than its seed alone. The same seam replays
  that stored terrain on load, so the file opens identically on a machine with no GPU at all.

<a id="note-3769"></a>

- **Android build retired** (2026-08-23) — a phone's memory ceiling capped exports at a fraction of
  what the pipeline produces, and erosion wants far more compute than a handset gives. The engine
  never depended on Android, so removing `:app` touched no generation code. Export now offers PNG
  or WebP; WebP is a quarter the size but not lossless, and `ExportSmokeTest` records what that
  costs.

<a id="note-3774"></a>

- **Web front end and WebGPU** (2026-08-24) — the interface moved into a shared `:ui` module and
  `:web` runs it in a browser: local storage for saves, downloads for export, WGSL compute for
  erosion. 70x on the erosion sweeps against the browser's single thread, agreeing with the CPU to
  seven parts in a million. Bringing it up cost two false starts worth remembering: Compose puts
  its canvas inside a shadow root, so the page looked dead when it was working; and `target` is a
  reserved word in WGSL, so both shaders silently failed to compile and every dispatch was a no-op
  that returned a buffer of zeros as if it were terrain. Shader compilation is now checked.

<a id="note-3781"></a>

- **Hydraulic erosion** (2026-08-24) — stream-power incision, interleaved with the thermal sweeps.
  Rivers now run in valleys they cut rather than in whatever hollows the noise left: measured, the
  banks stand twice as high above the channel as before. Flow routing moved into `FlowRouting` and
  is shared with the river stage, so the valleys erosion carves are the ones the rivers later find.
  Costs about 10 seconds at 2048.

<a id="note-3786"></a>

- **Desert latitude** (2026-08-24) — deserts now sit where the horse latitudes are: 99-100% of
  desert falls in 15-45 degrees on all four audited seeds, against 43-97% before and 34% in
  aggregate. Two changes, both about mechanism rather than tuning. The latitude bands now scale the
  rain *rate* during the march instead of multiplying the finished totals, because a post-hoc
  multiplier cannot put rain back into air already wrung out by a mountain. And land now returns
  moisture to the air, scaled by that same band, so a rain shadow recovers downwind in the tropics
  and stays arid in the subtropics. `GeographyAuditTest` asserts the placement now rather than
  merely printing it.

<a id="note-3794"></a>

- **Erosion** (2026-08-23) — thermal erosion, as its own pipeline stage between tectonics and sea
  level. Halves the land sitting in thin strips on seed 234475, from 0.4% to 0.2%, and gives belts
  flanks instead of walls. Critical slope is held per unit of map rather than per cell so terrain
  wears to the same shape at any resolution, and the sweep count scales with the grid for the same
  reason. It is now the most expensive stage in the pipeline at 52% of a 2048 generation.

<a id="note-3799"></a>

- **Ocean currents** (2026-08-23) — surface flow is solved for rather than drawn: wind stress has
  a curl, and the stream function satisfying that curl inside a closed basin *is* a gyre. Poleward
  flow arrives warm on 85% of samples and the anomaly reaches ±7°C, which is the right order for
  a western boundary current. Sea temperature feeds evaporation and coastal climate, two new map
  layers draw the currents and the wind belts, and coastal habitability now answers to both — warm
  water for the harbour, cold upwelling on a shelf for the fishery.

<a id="note-3805"></a>

- **Geography audit** (2026-08-23) — see [GEOGRAPHY.md](GEOGRAPHY.md). Rules checked with
  `GeographyAuditTest` rather than assumed. Capital siting was the one clear violation and is
  fixed; the remaining deviations are recorded below.

<a id="note-3809"></a>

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

<a id="note-3824"></a>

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

<a id="note-3840"></a>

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

<a id="note-3854"></a>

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

<a id="note-3874"></a>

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

<a id="note-3894"></a>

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

<a id="note-3908"></a>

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

<a id="note-3938"></a>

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

## Closures and reopened cases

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
  **Closed 2026-12-30, OF:** `OutletFallTest` draws the sill, and showed the rule reading its fall to
  the sea floor (docs/DESIGN_LEDGER.md, OF).

<a id="note-696"></a>

- ~~**The history's continents' speeds and the cratonic plates' 28 mm a year (TH1-1, measured).**~~
  Closed by TH1-1b, 2026-10-21: the plates' balance carries the slab's resistance at the trench
  (`TectonicsConfig.slabResistanceKm`), and the plates more than half continental move at a median of
  29 to 31 mm a year after their breakup against Zahirovic et al.'s 28 (basal drag alone: 13 to 16),
  the continents parting at 33 mm a year against the 20 to 33 of today's Atlantic and Indian ridges
  (`TectonicHistoryTest`). Still off: every plate's median 58 to 62 against their 42, the plates a
  quarter to half continental 47 against 38, and a slab-pulled plate's speed still falls with its
  area (a slope of -0.23 in the logs against basal drag's -0.29 and Earth's 0.00); the ensemble's
  land hemisphere at 150 to 200 Myr reads 0.68 to 0.76 against Earth's 0.81.

<a id="note-1776"></a>

- ~~**The Earth-sized planet has half Earth's lowlands (K2).**~~ Answered by H1, 2026-10-10: the
  cause was where the sea stood on the platform, not the lowstand, the deltas or the margins. The
  crust was drawn for S2's submerged fifth and the platform floated at Earth's mean land elevation,
  so the land was the platform's whole hump, centred 600 to 700 m above the sea. With Earth's
  submerged share (0.29), the platform's freeboard (374 m) and the closed sags filled to their
  spill, seed 42 at 1,024 rows holds 24.2% of its land under 200 m, 26.2% at 200-500 m, 25.9% at
  500 m-1 km and 16.6% at 1-2 km (docs/DESIGN_LEDGER.md, H1). `HypsometryTest` holds the bands.

<a id="note-2242"></a>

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

<a id="note-2258"></a>

- ~~**The map draws a world twice as wide as it is tall on a square sheet, so land that is round
  on the ground reads twice as tall as it is wide.**~~ Answered by Fix A, 2026-09-24: every picture,
  on screen and exported, is drawn on the true-shape sheet (`SheetGeometry`), a cell two pixels
  wide and one tall with its colour copied exactly and the ink laid over it at its own width; the
  cartouche quotes the sheet's one scale. The other half of the answer, grids twice as many cells
  across as down so a cell is square on the ground, is still open and reuses the same geometry.

<a id="note-2264"></a>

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

<a id="note-2445"></a>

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

<a id="note-2489"></a>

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

<a id="note-2566"></a>

- ~~**A lake in two pieces (C1b2).**~~ Gone on A1-1's ground and the clause armed; the rule it exposed is untraced. `LakeBodyTest`: on C1b2's rain seed 1234's lake 71 and seed 99's lake 95 at 512 rows are each two pieces at one level, which L1's rule says cannot happen; a lake rule the rain exposed, not traced. A C1b2 known failure. 2026-10-09, C1b2.

<a id="note-2567"></a>

- ~~**The climate's two seasons are both hemispheres' summer, then both their winters (A1a).**~~ Done at A1-1: the energy balance exports the calendar's July, January and the half-years about them (April to September, October to March, Peel, Finlayson and McMahon 2007) from its daily year, and the march, the belts, the pressure winds, the inversion, the sun, the sea ice and the snow balance read them; Koppen keeps each place's own warmest and coldest month, bit for bit as before, and the biomes read each cell's warmer half as its summer. See docs/DESIGN_LEDGER.md, A1-1. 2026-10-09.

<a id="note-2621"></a>

- **Closed 2026-10-19 by Site 7.** *The site's data frame frames sea.* `SiteImagery.DATA_FRAME_WINDOW` had been framed on a south-western peninsula of seed 718106's, whose land covered 15% of the frame on H1's ground, so the rainfall layer was clear over 85%, the currents' over 13.5% and the rivers and lakes covered 0.43%. The page's world is now seed 42 and the frame is 1500,1440: land 62%, the rainfall layer clear over 36.3%, the currents' over 61.9%, the rivers and lakes covering 1.59%, and the two clauses of `SiteAssemblyTest` that carried the known failure are plain assertions. 2026-10-11, M1.

<a id="note-2720"></a>

- ~~**The render records are pinned in two places and the regenerator only writes one of them.**~~
  Closed by R1, 2026-09-21, and confirmed on the merged tree. `PenAndInkTest.RECORDED_STYLES` is a
  getter onto `RecordedRenders.STYLES_AT_512` now, so the file whose KDoc calls itself "the one
  place a chunk that moves the ground re-takes them" is the one place, and `RegenerateRecordedRenders`
  writing it is enough. The long per-chunk history comment that says *why* each re-take happened
  stays on `PenAndInkTest`, above the getter, because that is where a reader of the guard meets it.

<a id="note-2739"></a>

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

<a id="note-2775"></a>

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

<a id="note-2881"></a>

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

<a id="note-2902"></a>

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

<a id="note-3002"></a>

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

<a id="note-3040"></a>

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

<a id="note-3053"></a>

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

<a id="note-3094"></a>

- ~~**Two `JumpFloodDistance` callers still measure north-south distance with the cell's width.**~~
  Closed on every grid the application makes by the switch to square cells, 2026-09-29, Q6: since Q5 every size is a grid twice as many cells across as down, so a row and a column are the same length on the ground and the cell's width is its height: the glaciation's two distances are
  kilometers both ways. A test's grid of cells twice as wide as tall still has it. As it stood:
  S2b gave the flood a row scale and passed it from `PlateStage`'s craton reach and sea-floor age,
  and Fix 2 from `ClimateStage.waterDistance`, `SeaLevelStage`'s distance to land and
  `PlateStage.boundaryDistance`, with a guard apiece. What still counts cells and converts with
  `cellWidthKm`, so reaching half as far north-south as the kilometres it is given, is
  `GlaciationStage`'s distance to the ice edge and distance to ice, which belong with the ice's own
  redesign. 2026-09-14, S2b; 2026-09-24, Fix 2.

<a id="note-3113"></a>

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

<a id="note-3232"></a>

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

<a id="note-3245"></a>

- **Reopened 2026-10-08 at C1b**, whose rain moved the ground: four sea cells of the export's world come back over its shoreline (`DataExportTest`, a C1b known failure), the cause still untraced. **Closed again 2026-10-08 at K2**, whose worlds have no sea cell over its shoreline; the clause is armed, and the cause of the cell L1's worlds had was never traced. **Reopened 2026-10-03 at L1's review round.** L1's first rifts moved seed 42's ground and took the cell with it, and the clause was armed (closed 2026-09-29); with the rift valleys at Earth's width one sea cell of seed 42 at 512 rows stands over its shoreline again, where is not located, and `DataExportTest`'s clause is recorded again as a known failure. The cause is still not traced. *One sea cell of seed 42 at 512 rows stands above the shoreline the sea stage cut.* At column 33,
  row 414, beside the land, 9.0e-5 of the field (about half a meter) over the line; the same seed on
  the 512 by 512 grid has none. `DataExportTest`'s open-sea clause, which the heightmap draws
  faithfully, runs as a known failure on it. Which of the sea stage's rules leaves water over the
  cut (the drowned valleys, the littoral grading, the enclosed-sea repair) is not traced.
  2026-09-28, Q4.

<a id="note-3299"></a>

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

<a id="note-3437"></a>

- ~~**A lake can be a dead-straight diagonal bar.**~~ Fixed at F18 (2026-09-13). The cause was not a
  tie among near-equal descents, as the jitter's case would have been: on the apron the trench
  crossed, the drop to the winning diagonal was 1.9489e-02 and to the runner-up 1.5050e-02, the same
  two figures to four digits at seven cells running. The plane simply faces 83% of the way from the
  cardinal toward the diagonal, and rounding a bearing to one of eight makes that 100% every time.
  `FlowRouting.flowDirections` now takes the direction from Tarboton's steepest triangular facet and
  draws the one receiver across it at the bearing's own share (Rho8), so the course follows the same
  slope without being ruled. Census of straight bars 1/0/0/0/0 before, 0/0/0/0/0 after. See
  `StraightRunTest` and `GEOGRAPHY.md`.

<a id="note-3446"></a>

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

## Earlier designs and experiments

<a id="note-141"></a>

- **A small world's ocean solves on the full 1,920 by 960 grid (P5D, measured and declined).** At
  256 rows a solve on twice the map's rows keeps the anomaly within 5.8 to 7.2% of the full solve's,
  the coast's rain within 0.53% and the land's biomes within 0.41%, but takes 40 to 51% of its time
  against a bar of half set beforehand, 1.7 to 4.5 s off a world of 24 to 27 s; and a small world's
  ocean would stop matching its larger twin's, which `OceanStage` promises. Reopen it only if small
  worlds' generation time becomes a priority. 2026-12-25.

<a id="note-426"></a>

- **The Mountain height dial is retired (TH1-2).** It set the stamped Andean belts' height
  (`tectonics.andeanHeight`), and those belts no longer exist: the belts are the history's crust.
  An old link's `mountains=` is set aside with the usual notice. A physical replacement, if one is
  wanted, would be an input the physics takes (the plates' coupling, the orogens' wear time), not
  an outcome. 2026-10-24, TH1-2.

<a id="note-1180"></a>

- **Grid convergence (W2e, measured, holds).** On seed 42 the land rains 756 mm at 512 rows and 763
  at 1,024 (x1.009) and desert covers 6.8% and 7.6% of the land (`RainPlacementEarthTest`'s
  cross-grid clause, bars 5% and two points; the ungated climb grew 11 to 15% between the grids
  before W2e). The climb reads the ground smoothed to 15 km, a length on the ground, so a finer grid
  resolves the same slopes. 2026-10-17, W2e.

<a id="note-1412"></a>

- **The march's water where the zonal wind parts (A1-6c).** Fixed: a cell's column water is now its
  parcel over the speed through its downwind face, not its center's (`MoistureMarch`, the leaving
  speed). Under a wind turning as a rigid body about an axis through the equator, which crosses both
  poles and converges nowhere, the polar rows at 256 rows rained 2,959 mm against the mean's 710 and
  single cells beside the meridian the wind runs up 580,426 mm; now 789 to 801 against 843
  (`MoistureMarchPoleTest`). What is left: at the divergence line's own cells the rain stands about a
  third under their neighbors' (313 against 468 mm), since the march still marches each row along
  its own sweep; and with the axis at 45 degrees the polar rows stand 4% over the mean where the
  equator's stand at it. 2026-10-12, A1-6c.

<a id="note-1644"></a>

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

<a id="note-1743"></a>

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

<a id="note-1906"></a>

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

<a id="note-2366"></a>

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

<a id="note-2422"></a>

- **A planet's size and spin are not yet settings.** Everything the ocean solves reads the radius
  from `WorldScale.radiusMeters` and the spin from `WorldScale.ROTATION_RATE_PER_S`, and
  `OceanPlanetSizeTest` holds the laws at twice the radius, the eddy diffusivity's equatorial
  deformation radius among them (`OceanHeat.diffusivity`); what a setting would still need is
  every other stage's lengths audited the same way, and a spin read from the setting where
  `ROTATION_RATE_PER_S` is read now. 2026-09-26, 4a.

<a id="note-2500"></a>

- **The moisture march does not conserve its water, in two places.** In `ClimateStage.marchLandStep` the parcel's stock is capped to the cold cap *after* its rain for the cell has been taken, so the water the cap removes over cold ground is neither rained nor carried: it leaves the budget silently. In `marchSeaStep` the rain over open water is reported (`moisture * seaRainPerCell`) but never subtracted from the stock handed to the next cell, so the ocean reservoir approaches saturation whatever the sea rain rate is set to. Both were found by reading the code against the ledger's recycling figure, which therefore does not by itself show the budget is right. The fix is an instrumented budget first (every source, every sink, the storage change and the boundary flux summing to zero per lap), then the two corrections, then re-measuring recycling and the interior mean; it belongs to the chunk on wetter interiors, because closing the sea leak alone will move every coast. Beside it: the 1,000 km depletion length cites van der Ent and Savenije (2011) for a figure that paper gives as 500-2,000 km for tropical and mountain recycling, with 3,000-5,000 km in temperate climates and over 7,000 in deserts, so the constant's justification is misread and the transport time and the rain lifetime want testing separately. 2026-09-21.
  **Measured at C1a.** `MoistureLedger` sums every term of the march per lap, and `MoistureClosureTest` holds the storage change to the sources less the recorded rain; it runs as a known failure. Pooled over the standard seeds at 256 rows the recorded laps leave 15.66 times their sources unaccounted: the open sea's rain never taken out is +15.73 of the sources, the cold cap -0.03 and the row blend (the entry below) -0.05. On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, in millimeters a year over the map's cells: sources 130, 113 and 146 (the sea 63, 58 and 66, the ground 67, 55 and 80), recorded rain 2,250, 2,150 and 2,199, unaccounted +2,120, +2,037 and +2,053, of which the open sea's unremoved rain is +2,143, +2,056 and +2,068, the cold cap -4.6, -6.2 and -6.6 and the row blend -17.8, -12.5 and -8.0. Closing the sea leak alone takes the open sea from 4,186, 4,126 and 4,110 mm on the sphere to 1,384, 1,373 and 1,334 (Earth's ocean takes about 1,030: Trenberth and others 2007), nine tenths of the excess, and takes the land from 445, 353 and 505 mm to 317, 248 and 364, because `ClimateStage.MM_SCALE` was fitted to the leaky march's windward coasts. Raining the cap instead of dropping it adds 10 to 16 mm to the land. 2026-10-08, C1a.
  **Closed at C1b.** The march carries water in kilograms per square meter as fluxes between rows and columns, takes the sea's rain out of the parcel and rains the saturated column's excess where the cold cap dropped it; `MoistureClosureTest` holds every lap to its sources less its rain within a millionth (it reads 2e-14) and the annual field the pipeline reads to its sources less its storage within a hundred thousandth. 2026-10-08, C1b.

<a id="note-2503"></a>

- **The march's sideways blend between rows makes and destroys water (C1a).** A slanting wind carries a parcel to a fractional row, and the march samples the column behind it at that row (`ClimateStage.marchRun`): an interpolation, not a flux, so where the slants converge the air that meets is dropped and where they diverge, or a departure is clamped at a belt's edge, it is copied. On the Earth-sized planet at 1,024 rows, by the ledger's per-cell account (`MoistureLedger.Cells.advectionGain`) averaged over five-degree bands, it takes 58, 191 and 94 mm a year net from the cells within 15 degrees of the equator (seeds 969495, 42 and 7), up to 294 in one band where the trades meet, takes 70 to 180 at 45 to 55 degrees, where the westerlies and the polar easterlies meet, and makes 85 to 270 in the bands beside the belt edges at 20 and 40 degrees. The same trades' convergence moved by a conservative donor-cell transport of the same slant piles into one or two rows, because the belts' meridional wind is a step at the thermal equator. 2026-10-08, C1a. **Closed at C1b**: the blend is gone; water crosses rows as donor-cell fluxes and eddy mixing, each taken out of one row and given to the other. 2026-10-08, C1b.

<a id="note-2504"></a>

- **The ground gives back water it was never given (C1a).** The return over land (`ClimateStage.marchLandStep`) relaxes the parcel toward saturation over `evapotranspirationLengthKm`, scaled by a wetness read off the previous lap's rain and floored at 0.15 for bare ground, and nothing bounds it by the rain the cell received. On the Earth-sized planet at 1,024 rows the ground's annual return exceeds its annual rain on 42.0, 40.2 and 40.2% of the land's cells (seeds 42, 969495 and 7), while the land as a whole returns 0.65, 0.62 and 0.63 of its rain (Earth's land about 0.6; Trenberth and others 2007, Oki and Kanae 2006). With the return switched off the land beyond 1,000 km of the sea takes 41, 47 and 69 mm against 237, 168 and 285, so the interior is held up by water from nowhere. 2026-10-08, C1a. **Closed at C1b**: the return is Budyko's share of the cell's own year of rain against FAO-56's reference evapotranspiration, the curve the rivers' runoff is the rest of, so no cell returns more than it was given. 2026-10-08, C1b.

<a id="note-2505"></a>

- **The climate measures a cell of the equator's width at every latitude (C1a).** The grid's cells are `worldWidthKm / cellsAcross` wide at the equator and `cos(latitude)` of that on the ground. The march charges every step a whole equatorial cell of rain, evaporation and return, and its slant is rows per equatorial cell of zonal travel; `MoistureBudget.convergencePerCell` takes the east-west gradient and the crossing time over the equatorial width; `PressureWind` takes its east-west gradients the same way; and `ClimateStage.waterDistance` measures distance in equatorial cell widths, so polar land reads far from the sea (the land counted 2,000 to 3,000 km from the sea on the Earth-sized planet lies at a mean of 48 to 72 degrees). At 60 degrees a step is twice its ground. Corrected in the march alone, the land's rain moves by 3 to 5% (445 to 465, 353 to 369, 505 to 522 mm on the sphere). 2026-10-08, C1a. **The march closed at C1b**: it charges every step its own ground, `cellWidth cos(latitude)`, and its blur is a Gaussian of one width on the ground. `PressureWind`'s east-west gradients and `ClimateStage.waterDistance` still take the equator's width. 2026-10-08, C1b. **`PressureWind` closed at A1-2**: its gradient is the sphere's (`SphericalOperators`), its smoothing a Gaussian on the sphere; `ClimateStage.waterDistance` still takes the equator's width. 2026-10-09, A1-2.

<a id="note-2507"></a>

- **W3's convergence term rains water it never gathered (C1a).** `MoistureBudget.convergencePerCell` adds the departure wind's convergence to the rain rate, so the converging parcel loses it, but nothing brings the converging neighbors' water in: mass continuity's sink without its source. Switching it off wets the land beyond 1,000 km of the sea from 237, 168 and 285 to 279, 194 and 298 mm and the land within 10 degrees of the equator from 808, 977 and 1,121 to 852, 1,004 and 1,138, which is W3's 7% drier summer interior with its cause. Within 10 degrees of the equator the term averages -0.0008 to +0.0010 of the column per cell against the flat rain's 0.0196: it supplies no ITCZ. 2026-10-08, C1a. **Closed at C1b**: the term is gone. Its successor, rain at the air's own convergence through the four sides of each cell, was checked on its own against GPCP's equatorial band, failed, and is a control switched off (`ClimateConfig.convergenceRain`; the entry on the march's misses below). 2026-10-08, C1b.

<a id="note-2510"></a>

- **`LakeWaterBalance.runoffShareOfRain` returns not-a-number for a vanishing positive rain.** Below about the potential evaporation over 3.4e38 the dryness overflows to infinity, `tanh(1 / dryness)` is zero and their product is not a number, which `coerceIn` passes through. No world is known to reach it; found by a probe that fed it the march's own first-lap rain. 2026-10-08, C1a. **Fixed at C1b**: worked in double, the infinite dryness's limit returned. 2026-10-08, C1b.

<a id="note-2521"></a>

- **The rain on the graphics card (C1b; built at W2g).** `GpuMoisture` marches every climate run's
  laps behind `MoistureAccelerator` and the acceleration switch, in mixed precision, held to the
  processor's rain within twice the coupled loop's settling bar and to its closure on its own ledger
  (`GpuMoistureTest`; docs/DESIGN_LEDGER.md, W2g). What is left of the entry is in the W2g entries
  below. 2026-10-18, W2g.

<a id="note-2548"></a>

- **The desert left the horse latitudes (C1b).** `GeographyAuditTest`'s band clause, asserted from Fix 3b, is a C1b known failure: pooled over the audit's worlds at 512 rows the desert's share of the 0 to 15 degree band's land is 2.95 times its share of all land, where Earth's is 0.27, and seed 42's 15 to 45 degree band holds 0.23 times it against Earth's 2.05. Measured causes, not fixed: in the warm half the belts' meridional wind converges from 10 to 25 degrees (the half sine peaks mid-belt, and the thermal equator stands at the tilt), so the subtropics take a monsoon's water in summer, and the orographic term rains it out of moist air on any climb; and the tropical continents' interiors are high dry plateaus some 900 km inland, which the march reaches with its water already rained out on the windward rise. The atmosphere's subsidence (the entry "Build the atmosphere") is what dries the horse latitudes on Earth, and the march has only the inversion's lid for it. `MeridionalWindTest`'s monsoon coast and `RainGeometryTest` print the figures. 2026-10-08, C1b. C1b2 restored the descent on every sink and measured the bands (the entry "The march's misses against Earth, after C1b2"). 2026-10-09, C1b2.

<a id="note-2549"></a>

- **The ice after C1b.** The march that closes its budget snows on the polar land the water the old march's cold cap dropped, and the ice grew: the ice-sheet biome covers 8.6 to 10.0% of the land's area on seeds 42, 969495 and 7 at 256, 512 and 1,024 rows alike (Earth 10.1; main 1.8 to 2.5); `SnowBalanceTest`'s share, a count of the grid's cells that weighs the polar land several times over, reads 24.4% on its four seeds at 256 rows and fails its bar of twice Earth's, where by area it reads 7.86% against the control's 17.48%, so on the sphere the control sits inside the bar too and the guard wants a control that fails it (or the bar re-derived) when it is moved to area; the sheets stand 7.0 to 7.8 km at their thickest against Earth's envelope (`IceSheetTest`); 6% of the cold dry interior is ice (`SnowBalanceTest`, against 2%); the ice adds 2.9 to 3.1% of the standing water as parallel grid-bearing bars (`GlaciationCombTest`, bar 2%); the sheets cut a trough's depth into 36 to 45% of seed 718106's flat frozen country (`GlaciationLatticeTest`, bar 15%); and the geometry census's ice surface, measurable now on seeds 7 and 1234 at 512 rows, holds a crease and a round rim on each and a round rim on 99. All are C1b known failures; the brief measured the ice and left it. The thickness and the lattice are the ice's own physics (`GlaciationStage`'s flow law and scour, set when the sheets were a few percent of the land), the share is the snow's, and which to move first is the ice chunk's to measure: the snow's resolution dependence first, since a law cannot depend on the cell. 2026-10-08, C1b. The thickness is Glen's law's at C1b2 (the entry "The ice after C1b2"). 2026-10-09, C1b2.

<a id="note-2562"></a>

- **Fronts along the belts' factor (C1b2).** `RainGeometryTest`'s straight-front clause, a C1b2 known failure: the rain's longest front straight along a row, a doubling within the blur's width either side over land of 250 mm or more, runs 2,267 km at 50 N on seed 42, 2,681 at 50 S on 969495 and 3,761 at 50 N on 7, against a bar of 600 km, a quarter of the weather's wavelength; C1b's head read 1,147, 788 and 821. C1b2's continuous zonal wind takes out C1b's seam (the wind's sign flipping on a row at full speed); what holds a row now is the belts' factor on the rain, a function of latitude and season alone, which the restored descent multiplies onto the climb's condensate too: with the descent off the cloud's conversion the same fronts run 1,284, 1,045 and 828 km (measured at C1b2). The cure is a descent that answers the geography, the atmosphere's (the entry "Build the atmosphere"), or a thermal equator read off the model's own temperature column by column, so the belts bend over the continents. 2026-10-09, C1b2. **At A1-5** the factor is gone and the descent is the atmosphere's; the fronts stand (the entry "The fronts along a row after the belts' factor"). 2026-10-10, A1-5.

<a id="note-2565"></a>

- **The drawing's constants on C1b2's gallery world.** The gallery's 12,000 km world is cold and dry on C1b2's rain: its closed forests a few thousand cells and its ice 59,000, so Scroll draws the steppe 165% of the way from desert to forest (`ClimateTintTest`), and a cone at the ninth decile of its land slope, 2.31, floors 39 of 360 faces under the sky (`ReliefShadingTest`); both C1b2 known failures, with why the slope moved not traced. The exaggeration's clause passes again and is armed. 2026-10-09, C1b2.

<a id="note-2569"></a>

- **The mixed layer is fifty meters all year (A1-1).** Since the sea surface takes its share of the sun, the water at 35 degrees swings 2.8 C from July to January on seed 42, against the 6 to 9 C `docs/GEOGRAPHY.md` gives for Earth's sea surface there, and the July marine air still stands 1.5 C over the water where Kara and others (2007) find the sea warmer than the air nearly everywhere. de Boyer Montegut and others (2004), which the constant cites, put the summer mixed layer at 20 to 30 m: a layer that shoals in summer would warm twice as far, and nothing here makes it. 2026-10-09, A1-1. **At A1-6c** the summer layer shoals to Kraus and Turner's depth under the heat the surface takes in, 20 to 23 m at 30 to 40 degrees in summer, and the water at 35 degrees swings 6.9 to 8.0 C in the north on the three standard seeds at 1,024 rows; at 60 degrees it swings too far (the entry "The summer mixed layer at 60 degrees is thinner than Earth's"). 2026-10-12, A1-6c.

<a id="note-2588"></a>

- **The rain after the boundary layer: belts' rain factor, solved wind (A1-4).** Chunk 5 replaces the march's latitude-only belt rain factor (`ClimateStage.seasonalBand`, `MIN_BAND`) with the vertical motion; until then the march's sinks are the belts' while its wind is the solved one. Measured at 1,024 rows, seeds 42, 969495 and 7, before and after: land rain 421, 298 and 472 mm to 946, 835 and 911 (Earth 715 to 756, Trenberth and others 2007); sea rain 819, 847 and 736 to 596, 599 and 540 (Earth 1,032); desert 21.6, 30.1 and 28.3% of land to 8.4, 15.4 and 13.8% (Peel and others' 19.1). The cause is what W2's departure did and the solved wind does not: the belts alone (`pressureWinds` off) rain 1,140 mm on seed 42's land and 597 on its sea, and W2's thermal pressure, 2.48 hPa a degree of the half-year's whole departure from its row (the altitude's lapse and the weather noise in it), blew the continents' air out over the sea in winter; the dry model's land-sea heating makes 1.6 hPa (root mean square, 15 to 60 degrees, seed 42 July) against the terrain's 5.0. Ruled out on seed 42 at 512 rows (land 883 mm with the change): land's drag set to the sea's, 937; FAO-56's wind at its 2 m/s, 871; the sea's evaporation at the belts' 7.5 m/s, 912; no eddy pressure at all, 963. Earth's land rain is between the branch's and this; the vertical motion's descent and the marine air's cold seas are the two mechanisms still missing from the march. 2026-10-09, A1-4. **At A1-5** the factor is gone (`MIN_BAND`, `subtropicalDryness`, `seasonalBandSharpness`) and the march's sinks read the coupled atmosphere's vertical motion: land rain 885, 673 and 814 mm, sea rain 665, 725 and 622, desert 12.2, 20.7 and 21.3% of the land by area, by band x1.00/2.01/0.07, x0.77/1.60/0.20 and x0.59/1.74/0.18 (docs/DESIGN_LEDGER.md, A1-5). 2026-10-10, A1-5.

<a id="note-2593"></a>

- **The sea's current anomaly does not force the atmosphere (A1-4).** The land-sea heating is the energy balance's own columns blended by the marine air's reach, without the currents' anomaly, so the ocean's stress and the climate solve the same atmosphere and the currents are not forced by a wind their own warmth made. Nakamura and Miyasaka's cold eastern seas, the other half of the subtropical highs' forcing, enter with the marine air and the ocean's feedback (chunk 6). 2026-10-09, A1-4. **At A1-6c** the shallow heating reads the anomaly over the sea, and the ocean's stress is solved in rounds with it (`OceanStage`, `BoundaryLayer`); its own part of the equatorial basins' east-west pressure is printed by `AirSeaEarthTest`. 2026-10-12, A1-6c.

<a id="note-2601"></a>

- **The march carries the whole column on the surface wind (A1-5).** The march's water is the column's, moved by the boundary layer's wind, so where the layer converges the column's whole water converges with it, about twice what the layer's own water would bring (a column of 50 mm against the 23 mm of 125 hPa at 18 g/kg). It sets the loop's feedback near one in the tropics: the plain iteration's slowest lap-to-lap ratio is 0.65 to 1.00 on the standard worlds. A two-layer march, the boundary layer's water and the free troposphere's on their own winds, is the structural answer. 2026-10-10, A1-5.

<a id="note-2607"></a>

- **The fronts along a row after the belts' factor (A1-5).** With the latitude-only factor gone the longest straight front reads 2,369, 3,349 and 1,477 km on seeds 42, 969495 and 7 at 1,024 rows (A1-4 2,176, 2,223 and 2,060; bar 600; `RainGeometryTest`, a known failure). What holds a row now is the belts' own zonal wind and their zonal-mean ascent and descent, the Hadley cell's, in the boundary layer's convergence: zonal over the open sea, as the renders show. The basic state from the energy balance, and the storm tracks (chunk 7), are what should bend them. The 250 mm isohyet's straight edge, A1-2's known failure, is armed again. 2026-10-10, A1-5. **At F1** the cells rise at each longitude's own energy flux equator and the line no longer holds a row; what holds one now is in the entry "The fronts along a row after the circulation by longitude". 2026-10-12, F1.

<a id="note-3523"></a>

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

<a id="note-3545"></a>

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

<a id="note-3973"></a>

- **Realm governments are decided by cell counts, not areas.** `Atlas.government`'s empire and
  free-city bars count cells, so the same world exported at a finer grid promotes every realm: the
  `minCells` class of defect again. Express them as shares of the land and pin with the resolution
  contract. Found by the C2 sweep. 2026-09-12.

<a id="note-4126"></a>

- **Tectonic drift.** Requested 2026-08-23 as a stretch goal and not started. Plates already carry
  a drift vector, but it only classifies boundaries — nothing moves. Simulating it would mean
  stepping plates across several frames and accumulating the terrain each step, so a range records
  where a boundary *was* as well as where it is, and a coastline can carry a rifted margin that
  matches another continent's.
