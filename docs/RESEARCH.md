# Research and open questions

[TODO](TODO.md) | [KNOWN_FAILURES](KNOWN_FAILURES.md) | **RESEARCH** | [CHANGE_HISTORY](CHANGE_HISTORY.md)

Use these observations and experiments to decide what needs investigation. Some describe older builds. Reproduce the effect on current ground before changing a physical model or a test threshold. Move a decision with a clear next action into the work queue.

## Sections

- [Ice and exposed ground](#ice-and-exposed-ground)
- [Rivers, lakes and coasts](#rivers-lakes-and-coasts)
- [Crust, relief and erosion](#crust-relief-and-erosion)
- [Performance and device support](#performance-and-device-support)
- [Map design and settlement](#map-design-and-settlement)
- [Ocean and atmospheric circulation](#ocean-and-atmospheric-circulation)
- [Rainfall and evaporation](#rainfall-and-evaporation)

Each original note has an anchor based on its first line in `docs/TODO.md` at `a400f86f`. Search the Markdown source for `note-182`, for example, to locate the note that began on line 182.

## Ice and exposed ground

<a id="note-405"></a>

- **Glacial carving does not run in the belts' replay (TH1-2).** The ice carves the present ranges
  after erosion, as it always has (`GlaciationStage`); the replay of the belts' window runs rivers
  and slopes only, so the cirques and troughs of the window's glaciations are not in it. What it
  needs: the window's climate, where the replay takes the opening climate's rain, and a sheet and
  valley-glacier pass inside the replay's rounds. 2026-10-24, TH1-2.

<a id="note-1484"></a>

- **Openings in seed 7's perennial pack near 85 N (A1-6c).** The biome render of seed 7 at 1,024
  rows shows three patches of open sea inside the northern pack at 84 to 86 N, the largest about
  200 km across and 300 km down on the ground, where A1-6b's pack was closed; seeds 42 and 969495
  show none. The pack is the sea surface frozen through its own warmest half-year
  (`ClimateStage.seaIceMask`), and the summer mixed layer is now Kraus and Turner's thin one, so the
  summer half's water near the pole stands nearer the freezing point and the currents' anomaly can
  lift a patch over it. Not traced; Earth's Arctic pack at that latitude is perennial. 2026-10-12,
  A1-6c.

<a id="note-2564"></a>

- **The ice after C1b2.** A sheet is Vialov's profile from Glen's flow law (n = 3) under its body's mean snow balance, with Cuffey and Paterson's (2010) rate factor weighted through Robin's (1955) temperature column over Pollack and others' (1993) continental heat flow, the bed held at the pressure melting point where Robin would pass it. At 1,024 rows on seeds 42, 969495 and 7 the sheets stand 1.39, 1.81 and 1.57 km on average and 4.39, 4.88 and 4.22 km at their thickest (Earth's Antarctica 2.1 and 4.8); at 512 rows `IceSheetTest`'s four worlds stand 4.7 to 5.5 km at their thickest, two over Earth's 4,776 m (a C1b2 known failure); the ice-sheet biome is 6.1 to 6.5% of the land against 10.1. Not done, each a figure the sheets would move by: no strain heating and no sliding (both would thin them), plane flow where a polar cap's diverges (2^(1/8) thinner), one dome per body where the snow falls unevenly, and the distances the jump flood measures in the equator's cell widths, so a body near the pole reads its east-west reach several times over. Vialov's dome is flat across its top, so near the divide of `IceSheetTest`'s reported world the flow is the margins' datums showing through more than the profile (64.5% outward at 72.4 degrees, a C1b2 known failure); the flow clause's control moved to seed 2, whose dome fills 80% of its disc. 2026-10-09, C1b2.

<a id="note-1754"></a>

- **The glacier strength is the square root of the catchment's share, where Bahr's scaling gives
  0.375 (K2).** `GlaciationStage`'s `strength`, which sets a trough's depth, half-width and ice
  thickness, is `sqrt(ice / fullCatchmentCells)`; a valley glacier's thickness grows with its
  area to the 0.375 under Bahr, Meier and Peckham's volume-area scaling (1997), which K2 cites for
  the catchments' areas. Moving the exponent moves every glaciated world. 2026-10-08, K2.

<a id="note-2509"></a>

- **The ice-sheet share is a question about temperature, not rain (C1a).** The ice-sheet biome holds 1.77, 2.20 and 2.51% of the land's area on the Earth-sized planet (Earth 10.1%). With the year's rain raised to Earth's land mean (x1.6) the snow balance gives 2.05, 2.53 and 2.74%; five times the rain gives 3.2 to 3.7%, five times poleward of 50 degrees only 2.9 to 3.1%. With the rain as it is, 4 C colder gives 4.2 to 4.6% and 6 C colder 7.7 to 8.5%; x1.6 and 6 C colder gives 9.6 to 10.8%. The land poleward of 70 degrees, 6.7 to 8.2% of the land's area, has a mean annual temperature of -17.1 to -17.6 C and takes 16 to 19 mm. 2026-10-08, C1a.

<a id="note-2571"></a>

- **The perennial pack is five sixths of the winter pack, and the pole opens on the warmest month (A1-1).** The biome draws as sea ice the water frozen through its own warmest half-year, as before A1-1: 22.2, 20.6 and 26.5% of the sea on seeds 7, 42 and 1234 at 256 rows against a winter pack of 26.4, 24.3 and 31.2%, where Earth's minima are a quarter of its maxima (NSIDC: 6.5 and 15.5 million km² in the Arctic, 2.5 and 18.5 in the Antarctic). Read on the water's warmest month the shares are 8.2, 5.7 and 8.4%, Earth's ratio, but the pole's sea opens and a frozen stripe stands twenty degrees from it, because the energy balance carries no latent heat: a frozen column under the polar summer's sun warms past its melting point instead of melting its ice at it. The sea surface's sunlight is withheld from the frozen share of a band for the same reason. What would answer it is a sea-ice budget, growth in winter against melt in summer at the melting point, the sea's twin of the snow balance; and the stripe the pack's edge draws along a row is W1's finding still. 2026-10-09, A1-1.

<a id="note-2572"></a>

- **The ice after A1-1.** The calendar's halves and the sea surface's sunlight feed the sheets more snow: the ice-sheet biome covers 9.2, 8.2 and 8.8% of the land on seeds 42, 969495 and 7 at 1,024 rows (6.5, 6.1 and 6.5 before; Earth's 10.1), and `IceSheetTest`'s four worlds at 512 rows stand 5.3 to 6.6 km at their thickest against Earth's 4,776 m (4.8 to 5.5 before), the C1b known failure's signature re-recorded; the share of the land's *cells* at 256 rows is 24.5% (`SnowBalanceTest`, recorded again with C1b's note that a cell count weighs the polar land several times over), and the ice's comb, the share of the world's water it adds as parallel bars, reads 4.19% on seed 718106 and 2.07% on seed 42 where C1b2 recorded 2.04% on 718106 alone. The flow clause's control moved from seed 2, whose sheet filled 17.7% of its disc on A1-1's first pass, to seed 17 (99.1%); on that pass, of the eleven seeds from 1 to 25 that fill a third, four passed the flow clause, where five of seven did at C1b2, and four read an indifferent bearing's outward share or less (seeds 4, 6, 23 and 24). The reported world's sheet no longer fills a third of its disc, so its C1b2 known failure is not read and the clause is armed on seeds 42 and 17 alone. Not traced. 2026-10-09, A1-1.

<a id="note-2676"></a>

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

<a id="note-2687"></a>

- **A balance of nothing still decides a biome and a permafrost zone.** I3 gave the frozen mask a
  floor at the arithmetic's own precision, `SnowBalance.SMALLEST_MEANINGFUL_BALANCE_MM`, and the
  biome classification reads the same predicate. What is not settled is the ground *between* that
  floor and anything Earth would call a glacier: on the reported world 6,164 frozen cells carry a
  balance under 1 mm a year and 12,446 under 20 mm, against the 21-23 mm a year measured at Vostok
  and Dome A, which are the driest places on Earth that sustain a sheet. Raising the floor to an
  Earth figure would take about a third of that world's ice, which is a change to the ice share
  every world is judged on and belongs in a chunk that re-derives it rather than in a defect fix.
  2026-09-21, I3.

<a id="note-2766"></a>

- **The ice outlets ask for 0.72 of Sognefjord and what would settle it is more than four seeds.**
  The deepest cut asked for over the four standard worlds is 936 m against Sognefjord's 1,308, and
  it was 1,255 before the hydraulic rounds read the climate. The mechanism named above is
  plausible and unmeasured: an outlet trough deepens the valley the rivers left, a sheet grows over
  a cold interior, a cold interior is a dry one, and the rainfall weight gives dry ground the least
  water. What would turn that into a measurement is the correlation between a sheet's own
  pre-glacial dissection and the trough its outlets cut, over more worlds than four - the same
  sample problem the ice share carries, which GEOGRAPHY.md records. 2026-09-22, S3.

<a id="note-2814"></a>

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

<a id="note-2824"></a>

- **Koppen calls some of the continuous-permafrost ground forest, and nobody has decided whether it
  should.** `VegetationDensityTest` measures the disagreement between the two classifications of
  the same cell and holds it under a quarter of the zone; the density caps those cells at two
  fifths so anything reading the *field* is answered, but the Biomes view still draws taiga over
  ground whose active layer is too shallow to root one. Teaching `classify` to read the mask is a
  one-line change and a redesign of the cold end of the classifier at the same time, which is why
  W4 reported the figure instead of making it. Whoever opens it should decide against Earth first:
  the Siberian larch forests stand on *discontinuous* permafrost, so the question is only about the
  continuous zone and is narrower than it looks. 2026-09-20, W4.

<a id="note-2917"></a>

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

<a id="note-2933"></a>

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

<a id="note-2945"></a>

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

<a id="note-2958"></a>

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

<a id="note-3159"></a>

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

<a id="note-4085"></a>

- **The ice's own added water is still charged per cell.** With the drainage's share separated out,
  `GlaciationTest`'s resolution case measures the ice adding 2 cells of standing water at 512 and 46
  at 1024 on seed 718106 — nearly six times as much per unit of map, on a count too small at 512 to form a
  ratio. The drainage's own share keeps the 2.0 contract at 1.92. B4's. 2026-09-12.

<a id="note-4146"></a>

- **The sea never drowns a glacial trough.** A fjord is a trough the sea has flooded, and flooding
  one means re-cutting the sea-level percentile, which moves every other coastline on the map. So
  `GlaciationStage` grades its marine troughs down to the waterline instead: the depth and the
  islands are there, but high-latitude coasts get none of the long narrow inlets fjords actually
  are. See GEOGRAPHY.md's "Known deviations".

<a id="note-4278"></a>

- **The polar ice's surface is one circular profile per notch in its margin, and the notches are one cell wide.** Measured for X1a on the same strip of 969495 at 2048 after X1b's repair: 9,706 frozen cells are governed by **542 distinct margin sources**, one per eighteen cells, 27% of east-west ice pairs are governed by different sources, and 2,632 pairs carry a surface step over 50 m. On the governing-source overlay and the envelope's surface, the envelope is doing exactly what I3 built it to do — a lower envelope of profiles, creasing at ice divides rather than stepping — but on a margin fringed with one- and two-cell teeth every tooth is a separate profile origin, so the surface reads as a rank of semicircular fans rather than as a sheet, which is the "row of semicircular shapes" in the original report. X1b did not touch the envelope: repairing the blur took the sources from 758 to 542 and the 50 m steps from 3,818 to 2,632 and left the arcs. Whether the answer is a margin that is a body rather than a fringe (X1a's occupancy mask), a minimum body size before a frozen cell seeds a margin, or a profile whose datum is smoothed along the margin, is X1a's to decide and to guard. The nearest-margin distance and the raw `bed + thickness` were not overlaid, so that each arc's radius is its source's margin distance is inferred, not measured. 2026-09-22, X1b.

## Rivers, lakes and coasts

<a id="note-147"></a>

- **Lakes at sea level beside the sea (P5C, measured; whose they are is not decided).** Land below
  the shoreline beside the sea, mostly troughs the ice carved, now fills to the shoreline and reads
  as lakes touching the sea (4, 1, 0 and 3 at 256 rows and 15, 5, 1 and 4 at 512 on seeds 42, 7,
  1234 and 99). The lake balance no longer holds one below its brim (P5G). Decide whether the
  sea-level cut should make them sea. 2026-12-25.

<a id="note-361"></a>

- **Water the ocean cannot reach stands at the sea's level when it is larger than the Caspian
  (TH1-2c, measured).** The islet field in TH1-2b's site world was not the extended province: it lay
  on a 2.6-billion-year craton, an enclosed body of 5.3 million km2 whose floor stood 38 m under the
  sea's level on the median and whose sill, a notch the rounds cut through an old collision belt,
  stood 65 m over it. Larger than the Caspian, the sea-level stage keeps such water as sea (H5), and
  the craton's own relief, as rough as Earth's drowned platforms' (20 m within five cells against
  Hudson Bay's 18 and the Baltic's 24), came through as 75 islets, 14.2 per million km2, where Earth's
  drowned platforms carry at most the Baltic's 8.4 (`ExtendedProvinceTest`); at its own spill level
  the body would have held 16. TH1-2c's site world is another world (the lattice's turn) and its
  inland bodies read 3.4 to 6.1, but it holds 16 million km2 of such enclosed seas where TH1-2b's
  held 9, its cold cratons standing lowest under the hot back-arcs' rims; and the same pattern now
  shows on the standard worlds at 1,024 rows, which the clause does not read: seed 7 has an enclosed
  sea of 2.67 million km2 with 55 islets (20.6 per million km2) and seed 1066 one of 1.91 with 17
  (8.9), where TH1-2b's seeds 7 and 42 had none over 0.2 million km2 and 1066 one at 3.2. Whether
  water the ocean cannot reach should stand at its own level whatever its size, and what then
  becomes of H5's reasons for the cap, is the question; the cold interiors standing under the cut
  is the other half. 2026-10-25, TH1-2c.

<a id="note-874"></a>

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

<a id="note-1982"></a>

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

<a id="note-1999"></a>

- **The channel network the implicit incision leaves grows denser on a finer grid, and the round's
  length is not why.** `ScaleFreeTest`'s channel-head clause reads 1.38 to 1.48 from 512 to 1024 on
  the four standard seeds (1.42 to 1.54 once a lake falls with its outlet), over its 1.35, where the
  capped update read 1.15 to 1.23. Measured at Fix 3b's review round: at 1024 with twenty-four rounds
  of half the years, the density is 1.004, 1.019, 1.000 and 0.999 times the stock 1024's on seeds 7,
  42, 1234 and 99. The time step has converged; the growth is the grid's, and the round's length is
  not a resolution parameter for it. Not isolated: whether it is the criterion reading a slope over
  a shorter step, `F` doubling at a fixed catchment when the cell halves, or the routing. A 2048
  comparison would say whether it settles. 2026-09-25, Fix 3b and its review round.

<a id="note-2031"></a>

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

<a id="note-2207"></a>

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

<a id="note-2226"></a>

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

<a id="note-2550"></a>

- **The lakes on the wetter land (C1b).** The lakes take the annual runoff (`Runoff.annualRunoffMm`, Budyko against the march's potential evapotranspiration) and lose Penman's open-water evaporation, and the land rains more than Earth's and returns less of it (the entry "The march's misses against Earth"), so the catchments shed about twice Earth's runoff. C1b known failures: seed 59758's largest lake stands 1.10, 3.42 and 7.16 times the Caspian's share at 256, 512 and 1,024 rows, pooled over `OutletResolutionTest`'s six worlds 2.25 times it; two of `OutletIncisionTest`'s seeds start over the Caspian's share again and the notch takes their worlds' water to 0.68 and 0.76 of the control rather than under half; `LakeWaterBalanceTest`'s dry basin (217 mm of rain against 825 mm of open-water evaporation) holds 85% of its footprint against a bar of 50; `EarthLikenessTest` reads a lake-size exponent of 0.87 over 711 lakes against Downing's 1.06 and the drainage density peaking in humid country on seeds 42 and 99. Read as the rain's and not the lake balance's, since the largest lake grows with the grid as the orographic rain does; not separated further. 2026-10-08, C1b.

<a id="note-2652"></a>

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

<a id="note-2726"></a>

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

<a id="note-2796"></a>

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

<a id="note-2834"></a>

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

<a id="note-2857"></a>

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

<a id="note-3021"></a>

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

<a id="note-3067"></a>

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

<a id="note-3150"></a>

- **The drainage density has no Earth figure, only a regression bar.** `GroundTextureTest` holds
  the channel length per unit area within a third of what the pre-S2 tree measured, which is a bar
  against a generator and not against a planet. It was a fifth until this pass and moved because
  the ground now drains — the lake share fell from 1.73% of land to 0.70% against Earth's 1.48%
  while the density rose from 0.00256 to 0.0032 km/km², which are the same fact twice. What is
  missing is Earth's own channel length per unit area *at this instrument's support threshold* of
  275 km², which M1 never looked up because its own drainage row is a shape claim (density peaks
  on the dry side of the aridity index) and not a level. Until somebody does, the direction of a
  change in this figure cannot be read. 2026-09-13, S2.

<a id="note-3251"></a>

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

<a id="note-3392"></a>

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

<a id="note-3406"></a>

- **A graded coast has no barrier islands.** F17's littoral pass fills the re-entrants of Earth's
  third of the shoreline but does not throw a barrier across the mouth of one and leave a lagoon
  behind it, which is what Earth's depositional coasts are — Padre Island and the Laguna Madre, the
  Frisian chain and the Wadden Sea. A filled bay is one shoreline where a barred one is two, so the
  coast is short of both the coastline it should have and the tidal country behind it. The audit's
  K1 (wave climate and longshore drift) is the chunk that owns it. 2026-09-12.

<a id="note-3412"></a>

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

<a id="note-3429"></a>

- **The littoral criterion cannot tell a coastal plain from a flat coast on hard rock.** It ranks
  the shoreline by the height of the land within 187 km and takes Earth's 31%, because no height
  derivable from Earth lands on that share: the postglacial rise calls 59% of the shoreline
  depositional and a coastal plain's own gradient calls 1.9%. The quantity in the gap is lithology —
  Finland, the Canadian Shield and western Scotland are flat, ragged and rock — which H3, a queued lithology chunk
  would supply. Until then a world's depositional share is Earth's by construction rather than by
  measurement, and a world that genuinely had less low coast than Earth would not show it.
  2026-09-12.

<a id="note-3482"></a>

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

<a id="note-3493"></a>

- **A basin can be left standing at the waterline behind a sill at the waterline.** The post-cut
  outlet stops when it has cut a sill to the shoreline, correctly, and 10/5/23/22 hollows survive
  that on seeds 7/42/1234/99 at 512 over 15/12/189/47 cells. On Earth a barrier within a storm
  surge of the waterline is overtopped and scoured — the Bosporus is the case. E8 built the rule
  (cut the exit to a surge below the waterline, by the sea rather than any river, then re-label)
  and reverted it: it broke `DepositionTest`'s land pin, `GlaciationTest`'s ice control and
  `DeltaMouthTest`'s vacuity check, none with an Earth figure to re-derive from, to buy 1517 cells
  of 4.19 million at 2048. `WaterlineBasinTest` counts the population it would act on, which is
  also the population S2's rift subsidence will move. 2026-09-12.

<a id="note-3511"></a>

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

<a id="note-3533"></a>

- **The in-round outlet notch makes drowned basins larger, not smaller.** On seed 718106 at 512 the
  largest basin below the sea-level cut is 0.176% of the land with `ErosionConfig.outletIncision`
  off and 0.352% with it on: the notch cuts channels across ground that is dry at the lowstand and
  drowns when the sea returns, and those channels join hollows that would otherwise be separate
  basins. On Earth that is how the Bosphorus and the North Sea's Silver Pit work, so it is not
  obviously wrong — but it is the mechanism behind the one seed that now sits over the Caspian, and
  nothing measures it apart from this note. 2026-09-13, S1.

<a id="note-3560"></a>

- **Moglen's wet side flattens as the grid is refined.** R1's criterion has humid country carrying
  0.73 of the semi-arid drainage density pooled at 512 and 0.79 at 2048, and per seed the narrowing
  is larger than the pooled figure suggests: 1234 reads 0.81 at 512 and 0.97 at 2048, seed 7 0.80
  and 0.92. Every seed still turns the curve over, so the clause holds at both grids, but the margin
  is thinner where the grid is finer and the direction is consistent. The cause is in the criterion:
  it reads the gradient to a cell's own receiver, a finer grid resolves the steep ground orographic
  rain falls on, and the wet side therefore gains more from refinement than the dry does. Worth a
  measurement at 4096 before deciding whether it converges or keeps going. 2026-09-21, R1.

<a id="note-3987"></a>

- **D8 holds a bearing on smooth slopes.** On a planar hillside a drawn river runs 20-35 cells in
  one of the eight grid directions before it bends (seed 59758 at 2048, (34,1095) to (68,1095),
  drops 3e-3 to 9e-3 per cell), because steepest descent on a plane always picks the same
  neighbour. Real channels wander. The cure is a routing that carries direction between cells
  (D-infinity, or D8 with a seeded low-amplitude perturbation of the surface it reads), pinned
  by a straight-run guard against the current figure. Found 2026-09-12.

<a id="note-4093"></a>

- **Lakes never feed the moisture march.** Lakes are decided two stages after the climate, so no
  lake evaporates into the air above it: no lake-effect rain downwind of a Caspian or a Great
  Lake, and the interiors that used to drink from H5's spurious sea pockets are drier now that
  those are land. A provisional lake mask from the filled surface before the march (the way H2
  runs a provisional climate before the ice) is the cure; W3 in REALISM_AUDIT.md. 2026-09-12.

<a id="note-4098"></a>

- **Nested crescent lakes down a hotspot cone.** On 718106's southern rift at 2048 a cone carries
  a round crater lake and, below it, a stack of crescent-shaped lakes that are the cone's
  terraces ponded at successive fill levels. Whether the terraces are E3's supersampled stamp or
  the fill stepping down a smooth slope is not yet measured. 2026-09-12.

<a id="note-4102"></a>

- **The lowstand roughens every coast.** H5's base-level fall cuts every shoreline, not only the
  ones a river reaches, so the rise floods a fringe of small bays round whole continents. Earth's
  drowned coasts are indented where the rivers are and straight where they are not; the repair is
  to scale the stand's effect by local drainage, or to let K1's wave climate smooth the coasts that
  drift would (REALISM_AUDIT.md). Recorded by H5, 2026-09-12.

## Crust, relief and erosion

<a id="note-93"></a>

- **Below 36% ocean the extra land is ocean floor (P5A, measured; whether to floor the dial is not
  decided).** `TectonicHistory.targetContinentalShare` caps the crust at 0.9 of the sphere, with no
  recorded reason, so below 1 - 0.9 x 0.71 = 36.1% ocean the crust stops growing (0.78 of the map on
  seed 42). The sea cut still gives the coverage asked for: land 0.947 at 5% ocean, of which about
  17% of the sphere is ocean floor above the cut. Below 29% ocean no crust share can keep its 29%
  under water. Either floor the dial (0.05 to 0.95 today) at 0.36 or 0.29, or measure a history with
  less than 10% ocean floor. 2026-12-25.

<a id="note-161"></a>

- **The history assembles about four worlds in ten (P5A, measured; the cause is not established).**
  Over seeds 2001 to 2150 at 512 rows, the plate stage alone, the largest landmass holds three
  quarters of the land on 62 of 150 worlds, 0.41 against the ensemble's hypothesis of 0.25 and the
  0.31 of the cycle a supercontinent stands (`TectonicsConfig.assembledShareOfCycle`); 56 are
  intermediate and 32 highly dispersed, the median 0.639 against Earth's 0.54. On the 49 worlds never
  broken, 45 read assembled; so do 17 of the 101 that broke up. The code before phase 5 reads the same
  on the same seeds (61, 55 and 34, median 0.650), so it is not the exact craton flood's doing, though
  that flood took the calibration seeds from 13 to 17 of 30, past the test's bar of 15. TH1-1b read 9
  and 10 of 30, so TH1-2's plates may have raised it. `ContinentalConfigurationEnsembleTest`'s
  thirty seeds pass at this rate about seven times in eight: it needs more seeds to hold the rate, and
  either the history or the hypothesis needs changing. 2026-12-25.

<a id="note-241"></a>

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

<a id="note-298"></a>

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

<a id="note-320"></a>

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

<a id="note-339"></a>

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
  2026-10-25, TH1-2c.

<a id="note-354"></a>

- **The Andean ranges stand on the hot back-arc's plateau, less dissected than Earth's (TH1-2c,
  recorded).** With the heat the Andean stratum is held for the first time, 18 ranges over 39,410 km
  on the standard worlds, mean crest 2,816 m: crest zone low 0.083 and width CV 0.172 against the
  least dissected of Earth's (Mexico's 0.133 and 0.185; the Andes 0.312 and 0.455), high run 727 km
  and 2.08 massifs per 1,000 km inside Earth's (`MountainRangesTest`). The heat is a smooth field 75 km
  wide, and the ranges stand on it as on a plateau the rounds have not cut into valleys; Earth's
  Andes are cut by its wet north's and glaciated south's rivers. 2026-10-25, TH1-2c.

<a id="note-378"></a>

- **The site world's oldest extended crust lies under the ocean its columns stand above (TH1-2c,
  recorded).** On the world the lattice's turn now draws for seed 718106 at the site's settings, the
  extended province is 0.886 land against the 0.947 its columns predict on the stage's own heat
  and the plate stage's own waterline (`ExtendedProvinceTest`, bar 0.897). The 827 drowned cells
  are all in the ocean, not in an enclosed sea, at a margin; they were stretched about 185 Myr ago
  behind a trench that died about 177 Myr ago (half the heat left), most with 30 to 40 km of crust.
  The plate stage already stands them there (0.887 above the finished shoreline), so it is the
  platform's ground and not the rounds; what lowers it under its columns is not found.
  2026-10-25, TH1-2c.

<a id="note-421"></a>

- **The replay at its own step cuts a quarter less than at a finer one (TH1-2, measured).** On seed
  42 at 256 rows its rivers cut 370, 431 and 465 million km3 at its step, its half and its quarter
  (`BeltReplayTest`): first-order convergence, the change halving from 76 m to 42 m a cell, so the
  converged cut is about 500 million and the shipped step's a quarter under it. A higher-order step,
  or a finer one on the young belts only, would close it. 2026-10-24, TH1-2.

<a id="note-431"></a>

- **The design's Earth figures for the ranges came from a cut-down grid (TH1-2, measured; TH1-2b,
  settled).** The whole of ETOPO5 read 0.092, 3,010 km and 1.12 because the instrument read the
  ice domes of Greenland and Antarctica as ranges (crest zone low 0, a high run their whole length).
  The bars are now Earth's own ranges read by the same instrument on the same grid, ice left out,
  each stratum held to the least dissected of its kind (`MountainRangesTest.EARTH_RANGES`). The
  old stratum is held to every high ground on Earth's old crust at 500 m, swells and traps included,
  since a world's old stratum takes the same; held to the two old orogens alone it failed (high run
  699 km against 626, massifs 1.79 against 3.28). 2026-10-25, TH1-2b.

<a id="note-511"></a>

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
  The counts have moved since: see "The history assembles about four worlds in ten".

<a id="note-524"></a>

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

<a id="note-536"></a>

- **The narrow seaways inside the continents, by age (TH1-1, measured).** Water within 400 km of
  land on both sides along a row, a column or a diagonal, equatorward of 70 degrees, in pieces at
  least 800 km across: 7 to 30 a world over the sixty ensemble seeds (median 18.5) against Earth's
  26 read the same way on ETOPO5 at 512 rows (its marginal and inland seas, from the Mediterranean,
  Black, Caspian, Red and Baltic seas to Hudson Bay, the Gulfs of California and Saint Lawrence and
  the Indonesian seas). Of the history's 1,094, 415 lie on ocean floor or rifts under 50 Myr old
  (a median of 6 a world, 1 to 19), 318 on older, and 361 on drowned continental crust with no rift.
  The young ones follow the cycle: 10.1 a world where the breakup began under 50 Myr ago, 8.5 at 50
  to 100 Myr, 6.1 at 100 to 200, and 3.0 where it has not begun. 2026-10-20, TH1-1.

<a id="note-545"></a>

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

<a id="note-600"></a>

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
  failure then, armed again at TH1-2c, whose crust lands the cut inside the bar. Drawing the crust
  for the history's own 0.36 lands the uneroded cut on the datum (the
  calibration mean 12 m under) but on 0.45 of the planet, and the extra crust, drowned, parts the
  land: the ensemble went to 7, 24 and 29 assembled, intermediate and dispersed, the land
  hemisphere's median to 0.76. Not done; the margins' sediment and a stretching that grows with the
  opening (TH1-3) are what bring the drowned share back to Earth's, and the cut's place after erosion
  is the erosion's own question. 2026-10-21, TH1-1b.

<a id="note-1730"></a>

- **The plate partition has one population where Earth has two (K2).** Bird's PB2002 model (2003)
  has 52 plates, 14 large and 38 small, and Morra, Seton, Quevedo and Müller (EPSL 373, 2013) find
  plate sizes on Earth fall in two populations, a few large plates and a power law of small ones;
  Sornette and Pisarenko (2003) fit the small ones' tail. The generator draws a warped Voronoi of
  fifteen seeds: seed 42's plates on the sphere run from 2.77 to 0.28 of the 34.1 Mkm² mean, where
  Earth's Pacific is 3.0 of it and its minor plates go down to 0.007. A partition that draws the
  large plates and then the small ones at their boundaries, by those distributions, is its own
  chunk, and moves every world. 2026-10-08, K2.

<a id="note-1783"></a>

- **The platform still stands in the 500 m to 1 km band more than Earth's (H1).** Pooled over the
  standard worlds at 512 rows the band holds 0.276 of the land against ETOPO5's 0.196 and the 0.029
  Earth's continents allow a world of seven; at 1,024 rows seeds 42, 969495 and 7 read 0.259, 0.212
  and 0.283, which is Africa's figure rather than the world's. The other three bands are inside
  Earth's. Not isolated: the craton's tilt lifts the interior about 180 m above the mean column
  (with the tilt taken out the band reads 0.228 on seed 42), and the hydraulic rounds lower the
  platform by about 190 m in the few million years they stand for, where Earth's platforms have had
  hundreds of millions. `HypsometryTest` runs it as a known failure. 2026-10-10, H1.

<a id="note-1791"></a>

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

<a id="note-1851"></a>

- **The hotspot trails' plate turns are drawn from one measured turn (K2).** A plate turns at each
  of the planet's reorganizations by an angle drawn uniformly up to the Hawaiian-Emperor bend's 60
  degrees either way (`PlateStage.plateTurnRadians`): Earth gives the Pacific's turn well
  measured and no distribution of them. The plates' present drift alone builds the belts, so the
  turns live in the trails and nowhere else; a plate history that turns its plates at the same
  reorganizations would carry them into the belts, the sutures and the old crust (the tectonic
  history entry). 2026-10-08, K2.

<a id="note-2616"></a>

- **The collision rate trails this model's denudation (M1).** With uplift off the belts lose 0.261 mm a year pooled over the five seeds at 512 rows (0.189 to 0.328), so the rock uplift Earth's 0.50 of surface uplift asks is 0.761 mm a year against the 0.738 `TectonicsConfig.collisionUpliftMmPerYear` carries, past the tolerance (`IsostasyTest`). Re-deriving the setting moves every world and is the generator's, not a merge's. 2026-10-11, M1.

<a id="note-2978"></a>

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

<a id="note-3031"></a>

- **The thermal sweeps no longer give a mountain its flanks.** S2's third pass raised the critical
  slope from 12 m/km to 60, which is the gentlest of Earth's great mountain fronts read over a
  cell's width, and every measurement improved — the belt flank stopped being planed into an
  annulus, the coastline rose, the lakes fell. But the figures are flat from about 36 m/km upward,
  which says the sweeps now reach almost nothing a belt profile draws, and `GEOGRAPHY.md` still
  says they are what gives a mountain its flanks. They are not; the rivers are. Either the claim
  should go or the sweeps should be given a threshold that means something at a 23 km cell, which
  is a question about what a sub-cell distribution of slopes does and belongs with lithology (H3)
  rather than with a constant. 2026-09-13, S2.

<a id="note-3080"></a>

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

<a id="note-3169"></a>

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

<a id="note-3182"></a>

- **The continental crust's altitude spreads by a fifth more than Earth's.** With the field on an
  absolute ruler the spread can be read directly: over the five standard worlds at 512 the standard
  deviation of altitude over cells that are more than half continental crust is 1,341 m. Earth's,
  worked from its own hypsometry — 71% land at a mean of 840 m and a spread near 1,090, 29% drowned
  at a mean near −400 and a spread near 500 — is about 1,110. The excess is the same one the entry
  below names as too much high ground, and it is now a single number that a guard could hold if
  anybody decided which of the model's amplitudes should give: the margin's relief, the belts'
  along-strike swell, or the gravitational limit. 2026-09-13, S2.

<a id="note-3190"></a>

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

<a id="note-3211"></a>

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

<a id="note-3222"></a>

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

<a id="note-3311"></a>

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

<a id="note-3502"></a>

- **A coastal rift's dry hinge shelf needs subsidence, not water.** Measured three ways now and the
  third is E8's: the author's trough on 718106 at 2048 keeps 29% of its flat floor wet, and 30% is
  the ceiling for *any* marine process, because only 2215 of its 7397 floor cells stand below the
  sea-level cut. It is already an arm of the sea — 1635 of the 2158 wet cells are ocean — so there
  is no sill to breach. To cover 60% of the floor the water must stand at 0.095 of the land's
  relief, about 760 m up, which is a perched lake behind a dam and is the pre-H5b world whose
  largest lake was four times the Caspian. E7 refused deepening the stamp and hashing sub-basins
  onto the floor on the same bar. What is left is subsidence that scales with how far the rift has
  opened (S2 in REALISM_AUDIT.md). 2026-09-12.

<a id="note-3993"></a>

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

<a id="note-4007"></a>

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

<a id="note-4070"></a>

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

<a id="note-4107"></a>

- **Hotspot cones on land are eight-sided.** At low ocean coverage an oceanic plate's hotspot chain
  surfaces as volcanoes and each reads as a faceted cone. Seen on seed 718106 at 62% ocean, 2048.
  E3 showed the cause is not the distance metric — the stamp's falloff was always Euclidean — and
  supersampled the stamp; G4 has since made every other distance field Euclidean too, so if the
  facets are still there the remaining suspect is erosion cutting radial gullies along the eight D8
  bearings down a symmetric cone. Not re-checked at 2048 since E3.

<a id="note-4140"></a>

- **Island-arc ridges run dead straight** where a real arc bows convex toward the subducting
  plate — seen on seed 1234 as a bar across the centre and a spine down the north-east. Worth a
  curvature term along strike when someone next opens `PlateStage`.

<a id="note-4211"></a>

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

## Performance and device support

<a id="note-53"></a>

- **An ocean edit re-runs erosion and the sea for the answer they had (P1e, recorded; whether to
  drop the two clauses is not decided).** The erosion guard holds the `ocean` section while the
  climate feed is on, which is the default, and the sea guard holds it while the ice and its snow
  balance are on. Both stages read that section only through a provisional climate over
  `OceanStage.withoutCurrents`, whose anomaly is zero whatever the section says: `enabled` gates terms
  that add the anomaly, `coastalReachKm` and `coastalInfluence` scale it, and `upwelling` is read by
  the ocean stage alone. On seed 99 at 128 rows none of the four moves a branch of the erosion or
  the sea result, with the feed on or off. So moving an ocean slider costs twelve hydraulic rounds
  and an ice sheet that come out as they were. `IncrementalReuseTest` now fails if an ocean change
  moves a stage before the ocean's, which is the day the clauses begin to decide; until then
  dropping them would make an ocean edit as cheap as a climate edit with the feed off, at the price
  of the guards no longer stating everything the two stages read. 2026-12-18, P1e.

<a id="note-177"></a>

- **The terrain's noise has no path on the graphics card (P5B).** `PerlinNoise` runs on the
  processor alone, which the rule for heavy per-cell work asks to change. Two smaller matters beside
  it: `SphereNoise.OCTAVE_OFFSET` leaves octaves 1 and 2 sharing corners, as its comment now says, and
  parting them would move every world; and `fbm` leaves a seam where its lacunarity is not a whole number
  (`TerrainConfig.lacunarity` is 2 by default). 2026-12-25.

<a id="note-387"></a>

- **The unresolved relief and the back-arc's heat have no card path (TH1-2b).** Both are per-cell
  passes on the processor: the relief is read once and spent inside the rounds' incision, which has
  no card path, and the heat is a Gaussian blur in the plate stage. 2026-10-25, TH1-2b. **TH1-2c:** the
  back-arc's age is read onto the map by the crust map's pass, card included (`GpuCrustMap`); the
  heat's blur and the relief stay on the processor.

<a id="note-417"></a>

- **The belts' replay has no card path (TH1-2).** It costs 2 to 3 s a world at 512 rows and about
  12 s at 1,024 (`BeltErosion`); its rivers' flood and order are sequential, and its slopes' sweeps
  are the rounds' and would go to the card's sweep (`ErosionAccelerator.erode`) with a mask of the
  belts, which the card's sweep does not take yet. 2026-10-24, TH1-2.

<a id="note-656"></a>

- **The sea-level cut and McKenzie's heat on the processor (TH1-1b).** The sea's share is now cut by
  area, a weighted histogram and a sort of one bin (`SeaLevelStage`), and the plate stage's column
  carries a stretched margin's heat per cell (`Isostasy.Columns.stretchedThermalBuoyancyMetres`); both
  are per-cell passes on the processor beside the plate stage's other raster work, and belong with it
  on the card when TH1-4 moves the plate stage there. 2026-10-21, TH1-1b.

<a id="note-687"></a>

- **What TH1-4 must put on the card (TH1-1).** The map pass is on the card behind
  `CrustMapAccelerator` (`GpuCrustMap`, held to the processor by `CrustMapParity`: the share 2.4e-3
  at worst against a bar of 1.1e-2, the categories differing on 1e-5 of the cells). Still on the
  processor: the history itself, about 2.5 s of the plate stage's 3.9 at 1,024 rows warm, of which
  the per-point passes are the carrying of every sample by its plate's rotation, the ownership
  raster, the gap fill's floods, the boundary classification and its arcs and collisions, and the
  lower crust's flow (ten explicit substeps over every lattice edge); and the plate stage's raster
  floods (`boundaryDistance`, `cratonInteriorShare`), main's jump flood on the processor. 2026-10-20,
  TH1-1.

<a id="note-1078"></a>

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

<a id="note-1092"></a>

- **The march's reseason recomputes what a lap does not change (W2f, measured, not fixed).** A lap's
  reseason builds each season's ground pressure, layer depth, saturated column, cap, sea humidity
  and suppression from the air temperature, the sea and the ground, which the atmosphere's lap does
  not move (only the winds do: the transport, the climb, the descent and the sea's transfer). The
  saving was not measured; the largest of the recomputed terms was the descent's lift yield, which
  W2f tabulated (`ColumnWater.saturatedLiftYield`). 2026-10-18, W2f. The card's path does not
  (`MoistureMarch`'s `reseasonForDevice`): it builds the air's fields again only where the next
  season's air, sea, ice or inversion differ, and keeps the descent's yields for the run; the
  processor's path is unchanged. 2026-10-18, W2g.

<a id="note-1101"></a>

- **`IceSheet.VIALOV_SHAPE` is read through a lazy delegate in the climate's hot loop (W2f,
  measured, not fixed).** The execution sampler puts 2% of the climate's samples (12% of those
  outside the march and the atmosphere) at the getter (`IceSheet.kt`, the table's `by lazy`
  field), read at every cell of the ice pass; a plain field would not pay the delegate's check.
  2026-10-18, W2f.

<a id="note-1363"></a>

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

<a id="note-1468"></a>

- **The closed air-sea loop costs a world 13% (A1-6c).** `BoundaryLayerCostTest` on seed 7 at 1,024
  rows, measured back to back on one machine: 73.6 s a world against A1-6b's head's 64.9 s (82.9
  against 72.1 in the test's second world), over the 69 s A1-6b's ledger gives. The climate runs
  take 34.1 s against 30.3: 43 laps against 40, the march's lap 400 to 405 ms against 373 to 384.
  The rest, 4.9 s, is the ocean's rounds, four on that world, each solving the dry atmosphere over
  the anomaly and the sea again from where the last round left it; a round's sea solve already has
  the graphics path (`OceanStage.deviceRound`), the atmosphere's per-cell share is 0.31% of a world.
  Not cut. 2026-10-12, A1-6c.

<a id="note-1604"></a>

- **The acceleration saves no laps once the sweeps are held (A1-6b).** `AtmosphereCouplingTest`:
  the plain relaxed iteration settles all four worlds in 43 laps against the accelerated loop's 44,
  its feedback 0.59 to 0.63. Whether to keep Anderson's step is a decision; recorded.
  2026-10-11, A1-6b.

<a id="note-1662"></a>

- **Two evictions at once may let go of more than the cap asks.** Each process lists the shared
  world cache, sums it and deletes from the oldest without a lock over the whole directory, so two
  stores that finish together can each delete for the same excess. It costs generations only, never
  a wrong or partial world; a lock over eviction would close it if it is ever seen. 2026-10-10, WC1.

<a id="note-1738"></a>

- **The disc relief window has no graphics-card path (K2).** `GlaciationStage.localRelief` takes
  the largest and smallest height within a disc on the ground (`ReliefWindowShape.DISC`, which
  replaced the octagon rule 13 bans), one half-width slide per distinct row folded down the column.
  Neither the octagon nor the disc ever had a device kernel; the project's rule asks for one behind
  the accelerator seam, held to the processor's answer cell for cell. 2026-10-08, K2.

<a id="note-1813"></a>

- **The platform's basin fill has no device path (H1).** `PlateStage.fillContinentalBasins` is a
  priority flood over the whole grid, run once per world on the processor, like every depression
  fill in the pipeline (`FlowRouting.fillDepressions` has none either). A priority flood is
  sequential by construction; a device path would be a parallel fill (an iterative minimum-spill
  relaxation, held to the processor's answer), and its cost on the processor was not measured
  apart from the plate stage. 2026-10-10, H1.

<a id="note-1933"></a>

- **The audit tier still makes worlds at 2,048 and 4,096 rows (G1).** The application makes one
  grid, 1,024 rows, and opens saves of other grids; the audit classes that export, save and draw
  at 2,048 and 4,096 (`ExportAuditTest`, `SaveResolutionAuditTest`, `GpuExportBenchmarkTest`, the
  render galleries, `renderSiteImagery`'s figures at 2,048) were written for the ladder. Which of
  them still earn their minutes is a decision for the budget; the site's figures at 2,048 rows are
  a picture of a grid the application no longer makes.

<a id="note-1946"></a>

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

<a id="note-2123"></a>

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

<a id="note-2338"></a>

- **The ocean's device path is slower than the processor.** Chunk 4a's circulation and heat are
  solved on the card behind `OceanAccelerator` and agree with the processor to the bit, but each
  batch of relaxation passes goes to the card and comes back, and the multigrid's restriction,
  prolongation and Krylov steps stay on the processor between batches: the whole stage takes 5.0
  to 6.7 s with the device against 1.7 to 2.8 s without it on seeds 42, 718106 and 59758
  (`GpuOceanTest`). Keeping the whole V-cycle resident on the card, the transfers and the Krylov
  vectors with it, is what would make the device pay; until then the graphics switch costs the
  ocean time. 2026-09-26, 4a.

<a id="note-2526"></a>

- **The card's lap waits on each column's slowest crossing (W2g, measured, not changed).** A step of
  the card's lap is as long as its slowest row's crossing: at 1,024 rows on seed 42 the average
  crossing evaluates its sinks 3.1 to 3.3 times in the boundary layer and 5.6 to 6.3 in the free
  troposphere, as on the processor, but the worst crossing of a step evaluates them 73 times at the
  median step and up to 100 (the long, calm crossings walked in up to 32 steps toward their
  balance), and the crossings are about 200 of a lap's 330 to 360 ms on the card. Fewer
  evaluations for those crossings would be a change to the crossing on both paths (a step rule
  that reaches the balance in fewer steps), not a device's. 2026-10-18, W2g.

<a id="note-2534"></a>

- **The card's faces' solve and the wind's upload (W2g, measured, not changed).** Each step solves
  each queue's column twice in single precision by parallel cyclic reduction, about 15 us each at
  1,024 rows (60 ms a lap each), where a reduction of a few levels and the Thomas algorithm on
  the subsystems it leaves would do a third of the work; and the wind's sixteen fields a lap (134
  MB at 1,024 rows) cross to the card at about 1.2 GB/s through `glBufferSubData`, hidden behind the
  lap by uploading a stage of columns ahead of the sweep, where building the transport, the sea's
  transfer and the climb on the card from the four winds would carry half as much. 2026-10-18, W2g.

<a id="note-2579"></a>

- **The atmosphere's remapping on the card is held to the processor and not yet used (A1-2).** `GpuAtmosphere` carries a field down and up within single precision's rounding (`GpuAtmosphereTest`), but nothing in the engine carries a field to the atmosphere's grid on the card: the pressure wind's smoothing carries each of a world's thirteen pressure fields down and up on the processor, the whole field and its wind 0.47% of a world (`PressureWindCostTest`). Measured at 2,048 by 1,024 onto 150 by 300 (`AtmosphereRemapCostTest`, `GpuAtmosphereTest`): the area mean 1.0 to 2.6 ms on the processor and 7.5 to 11.9 on the card with its upload, so carrying down stays on the processor, 0.28% of a world at the design's eighty updates; carrying one field up 14 to 38 ms on the processor and 20 to 48 on the card between runs, uploading the coefficients and reading the field back each call, so the card is not yet the faster path, and the processor's carry is 9.3% of a world at four fields an update. When the coupled atmosphere carries those fields, the card's path wants its buffers resident and the drag balance on the card beside it, so nothing is read back between them. The forcing's filter on the coarse grid measured 12 to 19 ms a field, 2.8% of a world at the same count, which is the coarse grid's 45,000 cells and not the map's: the dry model's to budget, starting with why four implicit steps on so small a grid take that long. 2026-10-09, A1-2.

<a id="note-2584"></a>

- **The stationary-wave model wants a graphics path or fewer solves (A1-3, rule 8).** On Earth's coarse grid, 150 by 300, waves 1 to 100, with the machine's pool (`StationaryWaveCostTest`, audit tier, a world of 53.4 to 53.5 s at 1,024 rows, three runs): four levels factor in 30 to 53 ms and solve by back-substitution in 14 to 31 ms (162 MB of factors, read from memory each solve) or factor and solve at once in 37 to 43 ms; eight levels 219 to 224, 29 to 36 and 166 to 179 ms (692 MB); sixteen levels about a second a solve, factored afresh (2.9 GB of factors could not be kept). At the design's 8 factorings and 80 solves a world that is 2.9 to 5.4% of a world at four levels, 7.7 to 8.7% at eight and about one and a half worlds at sixteen, all over the measured exception's hundredth; a zonally varying drag solved by GMRES (the design's section 2.3) multiplies the solves by its iterations. The design's one-workgroup-per-wave block Thomas sweep on the card is the path; the chunk that couples the model decides its counts and builds it, held to the processor by a `GpuAtmosphereTest`-style comparison. 2026-10-09, A1-3. **At A1-4** the solves are cut to what a world needs: the basic state is the same in both calendar halves, so each wave is factored once and back-substituted for both halves' forcing, and no factor is kept between calls (`StationaryWaveModel.solveEach`); the ocean's stress and the climate share one boundary layer (`ClimateStage.atmosphere`), so a default world solves four (the erosion's two provisional climates, the glaciation's and the finished one), with no coupling loop until the rain heats the air (chunk 5). Measured (`BoundaryLayerCostTest`, audit tier, a world of 68.2 s at 1,024 rows in the same run): 340 ms a boundary layer at eight levels, of which 77 ms is the per-cell work on the map (carrying the pressure up and the drag balance, both halves), so 1.99% of a world in all and 0.45% on the map's cells, the latter under the measured exception's hundredth and held there by the test; the wave solve's 1.5% is the graphics chunk's, with the march's deferred kernel. 2026-10-09, A1-4.

<a id="note-2598"></a>

- **The coupled loop's per-cell work wants the card, and the loop its fields kept there (A1-5, rule 8).** Each lap carries both halves' condensation down as heating, back-substitutes both halves, carries each half's pressure up and balances the wind on it, and carries its convergence down and its ascent up: 11, 88, 66 and 66 ms at 1,024 rows on the machine's pool, 64 laps a world (16 a climate run, four climate runs), 17.9% of an 88.2 s world in all and 10.4% on the map's cells (`BoundaryLayerCostTest`, audit tier, a known failure at "10%"; A1-4's head made a 65.0 s world in the same harness). The remap's card path exists (`GpuAtmosphere`) and was measured no faster with an upload and a readback a call (A1-2); the loop would keep its fields on the device between laps, with the march's deferred kernel. Where the heap is under 5.6 GB no wave's factors are kept and every wave factors afresh each lap (`BoundaryLayer.wavesToKeep`; keeping as many as an eighth of a test worker's heap holds ran the deep tier's 1,024-row worlds out of heap): with none kept a lap's solve is 0.60 to 0.72 s on two threads where with the factors kept it is 0.14 to 0.15, a lap about 0.75 s in all, so the test tiers' worlds cost more than the application's, and a 128-row world took 69 s on a test worker's two threads; the everyday tier took 44 to 48 minutes against 33, and the interface's world tests were given fifteen minutes where the default was one. The loop also needs more heap: a 1,024-row world generates in 1,344 MB where A1-4's head generated in 1,280 (one pair of seasons and one atmosphere held at a time; before that, more than 1,344), and the deep tier's 3.5 GB workers, which hold shared worlds beside the one being made, ran out of heap in one to four of its tests. Fewer laps, waves above the forcing's spread truncated, or a factorization shared by a world's four climate runs (it differs only by each row's land share in the drag) are the places to start. 2026-10-10, A1-5. **At A1-6a** a lap carries the heating down in 9 ms on precomputed vertical shapes, back-substitutes the latent heating alone in 52 on the dry part solved once a run, and carries the pressure up and balances it in 59 and the ascent in 56 on a planned evaluation; a world's four climate runs take 9, 7, 9 and 10 laps (the erosion's second starting where its first settled), 35 in all and 26.6 s of a 61.3 s world on seed 7 at 1,024 rows, so the per-cell work is 6.1 to 6.6% of a world over two audit runs and 9.7 to 10.3% in all (`BoundaryLayerCostTest`, a known failure at "7%"). Still over the hundredth; the card path is unchanged. 2026-10-11, A1-6a.

<a id="note-2713"></a>

- **An export is bounded by the heap, and the graphics card has memory of its own.** The packaged
  application's heap is a share of the machine's memory (three quarters), which lifts the fixed
  12 GB wall an 8192 export hit, but the fields of an 8192 world still all live on the heap at once.
  The device already holds a field for the length of a stage (erosion, the ice, the ocean, the
  raster); keeping the world's fields resident in graphics memory between stages, or generating in
  tiles, is what would let an export outgrow the heap. Whether 8192 completes in 24 GB wants
  measuring first. 2026-09-20.

<a id="note-3360"></a>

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

<a id="note-4135"></a>

- **8192 exports.** Untested. 4096 peaks at 2.0GB, so 8192 would want roughly 8GB — inside the
  12GB heap, but the FFT buffers may not be.

<a id="note-4137"></a>

- **Landmark placement is single-threaded** at ~18% of generation time. Parallelising it means
  replacing the sequential RNG in its per-cell scoring with a position-derived hash, which would
  change which sites a given seed produces.

<a id="note-4158"></a>

- **The sky model doubles the processor's raster.** Twenty-four horizon samples a land pixel against
  the single lamp's four central differences: about 0.44 s against 0.21 s at 2048 and 1.65 s against
  0.81 s at 4096, measured on seed 42 at F13. The desktop draws exports on the graphics card, where
  it costs nothing measurable, but the browser has no raster device and pays it in full. If it ever
  matters, the horizon is separable — one sweep along each of the eight bearings with a running
  maximum is O(1) a pixel instead of three samples — at the cost of the two paths no longer being
  the same arithmetic per pixel.

<a id="note-4194"></a>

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

<a id="note-4279"></a>

- **A desktop that cannot make a 4096-row world cannot open one either, though its heap would hold it.**
  The library's opening limit is the generation ceiling (`WorldCeilings.desktopOpeningLimit`), so a
  16 GB machine refuses a 4096-row save. Its 12 GiB heap holds the opened world: measured under a
  10 GiB heap, the largest save's 6,592 MiB of arrays open into 7,176 MiB and are read whole
  (`docs/DESIGN_LEDGER.md`, P2a). What stands in the way is the application, not the store:
  `openSave` in `App.kt` hands the world over and asks the generation effect to draw it, and that
  effect's first act is `WorldCeilings.whyOutOfReach` against the ceiling, so a save above it is
  read and then refused with the previous map still on screen. Before the limit can go by what the
  heap holds, the application has to (1) draw an opened world without that gate, (2) refuse in a
  sentence the settings change or Generate that would make the world again at a size the host does
  not make, and (3) have the opened world drawn and exported measured on a 12 GiB heap, which
  nothing has done: the two-thirds-of-heap bound that was tried leaves the drawing about 1 GiB
  there. The bound itself is small: the largest size whose arrays (206 bytes a cell at format 28,
  counted from the section table) times 1.09 fill no more than two thirds of the heap, 10,764 MiB
  for 4096 rows. 2026-12-18, P2a.

## Map design and settlement

- **What a map of other proportions would ask (open).** Every map is half as tall as it is wide:
  `WorldScale.WORLD_HEIGHT_AS_SHARE_OF_WIDTH`, one constant, which the scale's own figures and the
  ocean's solve grid read. The terrain's noise and the plate stage's no longer rest on it:
  `GroundLattice.periodDown` is a period the lattice does not reach however tall the map
  (`NoiseLatticeTest`), and is the one they always had on today's maps. Three calls still hand
  `period` to both axes and would repeat inside a map taller than it is wide: the ice's hummocks and
  basins (`GlaciationStage`) and the weather (`ClimateStage`). Nothing beyond the constant and the
  lattices has been looked at, above all what takes a map's rows to run from pole to pole.
  2026-12-30.

- **Where realms start hangs on a few river cells (LO, measured).** `NationStage.habitability` gives a
  cell its river bonus at one discharge and nothing under it, and the realms' starting places are
  picked from the result, so a small change of flow moves whole realms. Over eight worlds at 256 rows
  the lakes' evaporation took the bonus from 9 to 49 cells (counted on four), 5 to 11 of some 17
  realms started elsewhere, and 69 to 100% of the claimed land kept its realm. Lowering every cell's
  flow at random by up to 10% does the same (66 to 100%). What would show whether it matters: the same
  figures with the bonus rising over a range of discharge in place of a step. 2026-12-30, LO.

<a id="note-820"></a>

- **Rivers' green corridors and wadi floors are mostly narrower than a cell (S1 Satellite look,
  round 2).** At 1,024 rows a cell is 19.6 km, and by the Nile's anchor (a 12 km valley floor for
  84 cubic km a year, widening as the square root of discharge, which the Tarim's 2 km poplar belt
  for about 5 cubic km a year agrees with) only rivers past about 220 cubic km a year water a
  cell's width; a wadi floor of 1.5 km at ten thousand square km reaches a cell only past about
  1.7 million. `SatelliteGround.corridors` draws a narrower corridor two cells wide, fainter by the
  square root of its width (an appearance choice), so most dry-country rivers show as faint
  threads and most wadis not at all. A finer drawn raster than the grid would let them be drawn at
  their own width. 2026-10-13, S1 Satellite look.

<a id="note-829"></a>

- **On an all-craton world the iron red covers about a third of the desert (S1 Satellite look,
  round 2).** `SatelliteStyleTest` measures strong red (over half its most) on 0.365 of seed
  969495's desert at 512 rows when every crust age is 1, against 0.373 that is at least a third
  sand; on the world's own crust it is about a sixth of the dry land at 1,024 rows. Half the dry
  land of seeds 969495 and 7 is crust of age 1, so the redness by age alone cannot pick the
  Sahara's few red ergs from its pale ones; the sand's own age (when it was last mobile) would.
  2026-10-13, S1 Satellite look.

<a id="note-843"></a>

- **The salt pans are a cell wide, and nearly all of them lie under the snow (the drawing audit).**
  `SALT_PAN_SOFTENING_KM` is 10 km, chosen from pictures of seed 42 at 1,024 rows: a pan of one
  cell keeps 0.60 of its white and each cell beside it takes 0.09, where 4 km gave the cells beside
  a pan nothing and 20 km left a pan of one cell 0.17. Three things that comparison found outlive
  the choice. **The style is one color a cell**, and on the application's grid a cell is one pixel
  of the sheet, so a pan drawn as a shape finer than a cell can only show as each cell's share of
  salt: an outline of a one-cell pan's own area puts 0.94 of it in that cell, and the picture is
  the 4 km one. **The pans are a cell wide**: 372 of that world's 530 are a single cell and 123 are
  two or three, and only 5 hold any cell with pan on all four sides; the rest of the larger ones
  are chains along a valley floor, which no softening makes into a flat. **Only 19 of the 530 lie
  clear of the snow** (5 of one cell, 7 of two or three, 7 of four to eight), taking clear as a
  warmest month above 12 C and a coldest above -5 C; the largest, 28 cells, is among the 511 that
  are white on white. A salt pan is a desert's feature, so that share wants looking at in the
  generator: where `LakeResult.playa` is marked, and whether a basin under snow or ice is dry
  for want of rain or only frozen. Not measured on another seed at 1,024 rows. 2026-12-18.

<a id="note-867"></a>

- **The satellite streaks' grain is modest at 512 rows (S1 Satellite look).** On seed 969495 at 512
  the streak field changes along the wind 0.47 as fast as across it, and along the wind 0.35 to
  0.76 as fast as along each grid bearing; the row-aligned control reads 1.08 along the rows. The
  census's own isotropy test asks for 456 blocks of chords and a world's deserts give fewer than a
  hundred, so `SatelliteStyleTest` measures the grain directly; a census over several worlds' deserts
  would measure it with the census's own statistics. 2026-10-13, S1 Satellite look.

<a id="note-1694"></a>

- **The narrow sea is decided by a square window (G2).** `NarrowSea.mask` calls a sea cell open
  only where it lies in an all-sea block as many cells across and down as a pen's width needs, two
  by two on the Earth-sized planet's 512- and 1,024-row grids, which is a thresholded square window
  of the kind rule 13 names. At two cells the square and a disc differ by a cell's corners, and the
  geometry census sees no clause on the coast it shapes; a disc on the ground, or the Euclidean
  distance the shore distance already solves, would remove the rule's exception. 2026-10-09, G2.

<a id="note-1700"></a>

- **The level-0 contour still inks the sea beside the coast (Audit III F-C4).** `Isobaths.ink`
  treats depth zero as a contour like any other, so sea cells beside land take contour ink past a
  tenth and the coast is drawn twice, the second time in the isobaths' cell staircase; `IsobathTest`
  keeps it as a known failure. 3,045 of 5,164 such cells at G2; 3,536 of 6,768 on seed 42 before the
  audit's phase 3 drawing package, whose floor reads land as depth 0 at the waterline
  (`GroundDifference`), and 411 of 6,768 after it. Since G2 the coast's own
  ink reaches the sea cells beside the shore too, so the two inks lie on the same cells; the fix is
  still to start the contours at the first interval, in the shader's copy as well. Out of G2's
  scope, which was the census's clauses. 2026-10-09, G2.

<a id="note-1709"></a>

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
  - **D4 and D5 of the Earth-size audit:** `NationsConfig.reach` and `seedSpacing` were never read,
    and left the settings with save format 29; realms fall under their own floor at Earth's size
    (C-42 had one of 670 km²), cause not isolated.
  - **The realm known failures:** `ClearStyleTest`'s realm fills under the margin, and
    `OceanCurrentTest`'s warm coasts, which read the realms' habitability.
  2026-10-08, K2.

<a id="note-1759"></a>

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

<a id="note-1769"></a>

- **The everyday tier's 512 rows are 39 km cells on the Earth-sized planet (K2).** Guards whose
  figure is a few cells of ground read the grid there: `GroundTextureTest`'s drainage density
  (0.0067 km/km² against 0.0136 taken on 23 km cells), `GroundIsotropyTest`'s coastline, and the
  operators and figures K2 moved to the calibration planet: the ground's texture, read against a
  box 94 km in half-width, cannot tell the texture rule from the grid on 39 km cells, where the
  control with the rule off already reads inside the record. Whether the everyday tier should be 1,024 rows on
  the Earth-sized planet is a budget question. 2026-10-08, K2.

<a id="note-1891"></a>

- **The coast pen is a share of the sheet (K1).** `MapRasterizer.COAST_SHARE_OF_MAP_WIDTH` is one
  pixel of the 2,048-pixel sheet it was matched on, where the river pen is now a width on the
  ground (`RiverPen.FULL_STROKE_KM`); on a planet three times as wide the coast is drawn three
  times as heavy against its rivers. `GroundFiguresTest` lets it stand by name until this is
  decided. 2026-10-05, K1.

<a id="note-2134"></a>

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

<a id="note-2161"></a>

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

<a id="note-2173"></a>

- **The top of the river density scale is the coastal comb again, by construction.** The top mark
  was asked to reproduce the old rule's drawing exactly, and the old rule drew the comb; so the
  crowding lattice, which runs at every mark, decides only the order there and the fullest square
  is the radical law's own (the figures are in the X1c row). Since C1 the exact reproduction holds on
  an export only, where every course is drawn: in a pane the law cuts on outgoing widths, so a brook
  no longer passes on the flow of the river it joins, and the trunks below the courses it keeps are
  drawn with them. Below the top the lattice still takes
  one eligible, affordable candidate per square before the extra ink goes anywhere (closure can put
  a candidate's trunks in squares already taken), but its lead shrinks as the mark rises: on
  the four standard seeds the fullest square is 2 against 7-12 without it at Earth's mark and 18-25
  against 19-26 at four times, before the top's 49-70. If the author wants a top mark that draws every river
  and still thins a straight front, it has to stop being the old rule: a cap per lattice square
  that the top keeps would do it, at the price of the exact reproduction. 2026-09-22, X1c.

<a id="note-2184"></a>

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

<a id="note-2197"></a>

- **The ink budget is spent in traced centreline kilometres, not in the kilometres the reader
  sees.** `RiverSelection.courseKilometres` sums the traced polyline including the step into the
  water, which is the same quantity the Earth reference measures, while the rasterizer cuts the
  last stroke back by half the mouth step plus half a pen width (`MapRasterizer.trimmedAtTheShore`)
  and skips any segment lying inside open water. The difference is a few parts in a thousand on
  these worlds and it depends on the resolution, the course count and the pen, so the density is
  reported in a unit slightly above the ink. Closing it means measuring the overlay's own segment
  lengths, which the selection cannot do because it runs before the overlay is laid out; the
  honest cure is to measure both in a guard and record the gap. 2026-09-22, X1c.

<a id="note-2415"></a>

- **The fishery reads a cold anomaly over a shelf as upwelling.** `NationStage`'s fishery rule
  (around its line 654) calls any negative anomaly over a shelf an upwelling. Since 4b-1 the ocean
  solves the upwelling itself (`OceanStage.upwellingMps`), and the rule could read the rate of rising
  water rather than its temperature's shadow; left as it is, measured through the coastal
  habitability gap (6.1% pooled, `OceanCurrentTest`). The site's data-view pictures (currents,
  temperature) also still show 4a's ocean and wait for the refresh after the square grid.
  2026-09-28, 4b-1.

<a id="note-2786"></a>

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

<a id="note-3540"></a>

- **A realm pays nothing for a climb.** The realm stage's cost surface was rewritten around
  catchments, and `NationsConfig.slopeResistance` and `terrainResistance`, which nothing read
  afterwards, left the settings with save format 29. Deciding what a realm should pay for a climb,
  which was what pinned borders onto mountain ranges, is still a change to the realm stage, and it
  would bring its own setting with its own unit. 2026-09-13, S1.

<a id="note-3956"></a>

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

<a id="note-3968"></a>

- **`ClimateStage` still says the river and realm stages read its 0..1 rainfall.** The comment above
  the normalised copy in `ClimateStage.generate` lists `RiverStage`'s and `NationStage`'s runoff
  weighting among the copy's consumers; since chunk 6 both read `precipitationMm` through
  `Runoff.annualWeightMm`. Left for the chunk that corrects that stage's divisor KDoc, since chunk 6
  was not to edit the climate stage. 2026-09-25.

<a id="note-4119"></a>

- **Match the visual style to the site.** Requested 2026-08-25 for the next version. The app
  currently uses stock Material 3 colours, which sit oddly next to the site it is embedded in. The
  theme is set in one place — `MaterialTheme` in the web and desktop entry points — so this is a
  colour scheme rather than a rewrite. Worth taking the palette from the site's own CSS rather than
  eyeballing it, and worth checking it against the nine map styles, which carry their own colours
  and should probably stay as they are.

<a id="note-4165"></a>

- **Aerial perspective was written for F13 and taken out again.** The plan asked for the low ground
  to be veiled slightly toward the paper; it was built, rendered and reviewed, and it cost the
  relief more contrast than the haze it stood for was worth — aerial perspective is a painter's
  device for an oblique view, and a map is a plan. If it ever comes back it should be a style's own
  decision, declared like the biome wash, rather than a physical claim about the air.

## Ocean and atmospheric circulation

<a id="note-135"></a>

- **Hadley edges do not move with the planet's radius (P5D, verified; not fixed).** The onset
  criterion is free of the radius, so on worlds of 12,000 km or less round the rising branch is
  clamped at a Gill radius inside fixed edges (240 of 512 columns on a 12,000 km world). It needs
  Held (2000)'s criterion with the gradient that conserves angular momentum, a redesign.
  `HadleyCirculationTest`'s smaller-planet clause should then test `forHalf` and not `cellsFor`.
  2026-12-25.

<a id="note-711"></a>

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

<a id="note-727"></a>

- **The subtropical highs stand equatorward of Earth's in winter (W2h, recorded).**
  `MeanCirculationEarthTest`'s new clause holds the highest sea-level pressure over the sea at 15 to
  45 degrees in each half and hemisphere, over the planet's area mean, to the NCEP/NCAR reanalysis's
  1991 to 2020 half-years: the strength pools at 11.9 hPa on seeds 42, 969495 and 7 at 1,024 rows
  against Earth's 11.0 to 12.7, inside (the circulation's pressure alone, the control, fails), but the
  latitude pools at 28.8 degrees against Earth's 32.5 to 35.0: the winter hemisphere's highest sea
  pressure stands at 21.9 to 25.9 degrees on every seed, with the winter ridge (the entry "The
  seasonal circulation against Earth"). The cells' winter edge, Held's onset on the winter's steep
  gradient, is where it sits. 2026-10-18, W2h.

<a id="note-747"></a>

- **The ocean's stress reads the zonal cells' edges (W2h).** `OceanStage.annualStress` lays the
  zonal circulation's stress on every column (`ClimateStage.beltWindOfRows`) and the boundary layer's
  wind beyond it, which since W2h stands on cells whose edges and belts move by sector, so the eddy
  part `|V| V - |B| B` carries the belts' own shift only where the local belts differ from the
  zonal. The gyres moved by under 5% of their Sverdrup transport (docs/DESIGN_LEDGER.md, W2h).
  2026-10-18, W2h.

<a id="note-757"></a>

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
     sector's baroclinicity is the next step (the entries above on 57.5 S and 19 S). **PF** found the
     step across the turn itself to be the march's, which passed a single row's water there, and
     mended it; what is left of this term is the kink in the convergence.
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

<a id="note-1197"></a>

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

<a id="note-1221"></a>

- **The planet's mean stands under Earth's on two standard worlds (W2c, measured, not fixed).** The
  annual temperature at the ground by area reads 12.80, 13.70, 12.85 and 13.84 C on seeds 7, 42,
  1234 and 99 at 512 rows against Jones and others' 14.0 (hemispheres 14.6 and 13.4), 12.94, 13.78,
  12.92 and 13.92 on 9ff725c9 (`SeaSurfaceEarthTest`, recorded). The energy balance is a sea-level
  model whose planet reads 15.4 C on Earth's land; Earth's 14.0 is at its ground, so the gap is the
  land's height times the lapse rate on each world, and seeds 7 and 1234 carry more of it. Not
  measured: each world's land share and mean height against Earth's. 2026-10-17, W2c.

<a id="note-1245"></a>

- **The subtropical sea evaporates under Earth's (W2b, measured, not fixed).** The march's sea
  evaporates 1,000-1,080 mm at 20-30 degrees against about 1,800 over the subtropical latitudes (Yu
  2007, OAFlux), under a scalar wind of 6.1-6.5 m/s where 10-20 degrees has 7.8-8.1. Diagnose after
  the sea's temperature is corrected, reading the wind, the air's humidity (the bulk formula reads
  Dai's marine 0.775 everywhere, not the column's) and the stability together; a transient wind
  raised for it moves the transport too. 2026-10-16, W2b.

<a id="note-1421"></a>

- **The cold tongue under the closed loop (A1-6c).** The sea and the dry atmosphere are now solved
  in rounds, the shallow heating reading the anomaly (`OceanStage`). The loop's gain is about a
  tenth: the first feedback round moves the anomaly by 6.6 to 9.7% of its size, the next by 0.7 to
  1.6%, and the equator's contrast moves from 0.10, 0.15 and 0.05 C to 0.12, 0.18 and 0.06 C on
  seeds 42, 969495 and 7 at 1,024 rows. The cause of the weak tongue is not the upwelling: on the
  standard worlds the solve grid's equator rows rise at 0.72 to 0.86 of the zonal stress's damped
  Ekman figure (the 0.28 `OceanUpwellingTest` records is the belts' aquaplanet, 0.27 as recorded now), the rest
  the convergence of the two halves' meridional stress, 0.15 to 0.27 m a day against 1.1 to 1.26.
  It is the thermocline's depth: the basins' -0.022 N/m² over 6,000 to 10,000 km tilts the
  equatorial thermocline from its 150 m mean to only 130 to 135 m in the east, short of the 100 m
  the upwelling draws from, so the east's rising water is the warm layer's own (a deep share of 0.06
  where the Pacific's -0.040 over 17,800 km gives 0.74). The tilt that would raise it is the Walker
  circulation's, driven on Earth by the warm pool's convection, and the ocean's stress reads no latent
  heat (the next entry). 2026-10-12, A1-6c.

<a id="note-1440"></a>

- **The summer mixed layer at 60 degrees is thinner than Earth's (A1-6c).** Kraus and Turner's depth
  under the global mean wind over the ocean stands 16 to 18 m at 60 degrees through the summer, so on
  Earth's land fraction the water swings 13.2 C at 50 to 60 degrees against Earth's 5 to 8, its
  warmest month 9.2 C at 60 against 5.5, and the land only 2.80 times the water (all recorded in
  `EnergyBalanceTest`). Earth's pooled zonal mean at 60 is mostly the Southern Ocean's, whose summer
  layer stays deep under the westerlies and over its upwelled water, where the energy balance has
  one wind for every latitude and no water beneath its slab. Deepening the winter layer to 75, 100
  or 150 m moved the swing by under 1 C, since the slices the summer leaves behind hold the late
  winter's water. 2026-10-12, A1-6c.

<a id="note-1449"></a>

- **The winter mixed layer is the slab's fifty meters (A1-6c).** Kraus and Turner's balance sets the
  summer layer; in winter the layer convects down to the depth the seasonal cycle stirs and no
  further, where Earth's winter layers reach 400 m in the Gulf Stream and the Kuroshio and 600 m in
  the Southern Ocean's Indian and Pacific sectors (Holte and others 2017, read). A one-column slab
  has no stratification beneath it to stop the convection, so the winter depth is a closure; it
  waits for an ocean with a thermocline under its mixed layer. 2026-10-12, A1-6c.

<a id="note-1506"></a>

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

<a id="note-1518"></a>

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

<a id="note-1555"></a>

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
  zonal stress, the 0.28 being the belts' aquaplanet's (0.27 as recorded now); the weak tongue is the
  thermocline's depth (the entry "The cold tongue under the closed loop"). 2026-10-12, A1-6c.

<a id="note-1567"></a>

- **The boundary layer's two convergences part in the subtropics (A1-6b).** `BoundaryLayerTest`'s
  one-layer clause reads seed 99's January half at 5 to 35 degrees outside its bar under the seasonal
  circulation; recorded, not traced. 2026-10-11, A1-6b.

<a id="note-1608"></a>

- **A cell whose moist wind turns against the dry wind's sweep is carried as calm (A1-6b).** The
  march holds every cell in the sweep the dry atmosphere's zonal wind gives it
  (`MoistureMarch`, "The sweeps are held"), so where the latent heating reverses the zonal wind, a
  monsoon's westerly in a dry easterly, the cell's zonal flux is the march's least speed. How many
  cells that is, and how much rain it moves, is not measured. 2026-10-11, A1-6b.

<a id="note-1625"></a>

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

<a id="note-2346"></a>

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

<a id="note-2392"></a>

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

<a id="note-2405"></a>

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

<a id="note-2520"></a>

- **The ocean's wind stress still reads the belts' old meridional step (C1b).** `SurfaceBelts` gives the gyres the belts' slope as a constant across each belt, where the atmosphere's meridional wind is now a half sine, zero at every edge and at the equator. 2026-10-08, C1b.

<a id="note-2570"></a>

- **The coast takes a quarter of the sea's anomaly and the sea's air all of it (A1-1).** The air over the sea now carries the current anomaly whole (Kara and others 2007), while `ClimateStage.applyMaritimeInfluence` still hands the land a blurred quarter of it, so the first land cell beside a cold current stands warmer than the air one cell offshore by most of the anomaly. W1 measured the corrected form making the coasts worse and recorded that the fix is a directed one along the wind; the atmosphere's marine-air chunk is where that wind will be. 2026-10-09, A1-1.

<a id="note-2576"></a>

- **The biharmonic is not accurate within a few rows of a pole (A1-2).** `SphericalOperators.biharmonic` is the Laplacian twice. Equatorward of 80 degrees it converges at second order on the harmonics (l = 8, m = 0, 1, 3 and l = 12, m = 6: 1.9 to 2.0e-3 at 240 rows), but over the whole sphere the waves m = 1 and 3 stand 0.23 and 0.50 off at every grid and do not converge: a second-order Laplacian's first rows carry an error of the order of the field's own small value there for every zonal wave but the mean, and the second Laplacian multiplies it by `m^2 / cos^2(phi)`. It stays symmetric and never negative, so as the dry model's hyperdiffusion (Ting and Yu's 10^17 m^4/s) it only damps, and most where a pole cannot hold a wave; read as a tendency near a pole it is wrong. The dry model must either take it as dissipation only or regularize the polar rows (a polar filter, or a pole condition per zonal wave). 2026-10-09, A1-2. **Replaced at A1-3**: the dry model's scale-selective damping is a Laplacian of vorticity, divergence and temperature (`WaveDamping`), built from the operators that converge over the whole sphere, so the biharmonic is read nowhere; a fourth difference would also have coupled rows two apart, which the block-tridiagonal solve cannot hold. Fixing the biharmonic itself (a pole condition per zonal wave, `s = sin^m(theta) g` with `g` even) is open if a later model wants it. 2026-10-09, A1-3.

<a id="note-2577"></a>

- **The dry model must show its winds and vertical motion converge on the atmosphere's grid (A1-2).** The grid's rule (`SphericalGrid.rowsForAtmosphere`) is proved for the forcing scales the guards read: the operators and the forcing path carry a Gaussian of the storm track's deformation radius, 970 km, to 1% at 150 rows on Earth's planet. The review's point stands for what the model makes from that forcing: the third vertical mode's deformation radius in mid-latitudes is about 100 km, and a response sharper than its forcing (near a critical line, in the boundary layer) would need more rows. A1-3 repeats the ladder on its own winds and omega before any guard reads them. 2026-10-09, A1-2. **Shown at A1-3** (`StationaryWaveReport`): with forcing spread on the ground (`WaveForcing.fromGround`), the winds, the 500 hPa omega and the surface pressure stand within 0.66% of the exact answer at 150 rows (extrapolated from the ladder 60 to 240 at second order), and within 0.4 to 0.8% for Gill's, Hoskins and Karoly's jets and Rodwell and Hoskins' benchmarks; the rule stands. Hoskins and Karoly's sharp-edged mountain read unspread on super-rotation (no critical line, the weakest damping) wants 200 rows for 1%. This discretization's modes are faster than the design's `N H / (n pi)` (95, 42 and 23 m/s at four levels), so at four levels the third mode's deformation radius in mid-latitudes is about 220 km, not 100. 2026-10-09, A1-3.

<a id="note-2578"></a>

- **The atmosphere's grid is set by the coast's filter, not the operators (A1-2).** The four operators meet 1% on the storm track's scale at 4.2 rows per deformation radius (90 rows on Earth's planet); the forcing path needs 7.1 (150 rows), because the diffusion that holds a coast's step to 2% overshoot (0.8 coarse rows wide) costs a feature of 970 km a percent of itself unless the rows are finer. A looser bound on the overshoot, or a filter that rings less for its width, moves the grid; the bound's derivation (0.4 C on Earth's 18 to 20 C July contrast across a west coast) is the place to start. 2026-10-09, A1-2.

<a id="note-2583"></a>

- **Four levels are not enough for the surface pressure (A1-3).** Against 24 equal-mass levels at fixed pressures (`StationaryWaveReport`, *the responses converge in the vertical*), the surface pressure of Hoskins and Karoly's 45 N heating stands 64% off (relative RMS) at four levels, 21% at eight and 4.5% at sixteen; Rodwell and Hoskins' monsoon 66%, 17% and 2.9%; their mountain 19%, 6.2% and 1.2%; the 500 hPa omega 20%, 7.8% and 1.7% for the heating. Where things lie does not move with the levels (the 45 N trough at +19 to +21 degrees, the monsoon's descent 4 to 8 degrees west of the heating, the super-rotation train's wavelength within 2 to 8% of 5,019 km on 2+BL, 4, 5, 8 and 16 levels); how deep they are does (that trough 1.79, 2.59, 2.18, 1.73 and 1.49 hPa). Four levels put the top layer's level at 125 hPa and carry no tropopause, and the gravest mode's speed keeps rising with the levels (79, 95, 119 and 175 m/s at 2+BL, 4, 8 and 16), as a continuous atmosphere's spectrum to zero pressure does. Before the coupled model reads the surface pressure: sixteen levels (cost below), or levels set by the tropopause with a sponge above it, measured the same way. 2026-10-09, A1-3. **At A1-4** the boundary layer runs on eight (`BoundaryLayer.LEVEL_COUNT`), 17 to 21% off twenty-four on the benchmarks' surface pressure where four were 50 to 65%; sixteen wait on the graphics path. 2026-10-09, A1-4.

<a id="note-2585"></a>

- **No Hadley circulation in the dry model's basic state (A1-3, the review's point 7).** The prescribed state is balanced (Jablonowski and Williamson's `v = 0`), so the Hadley meridional wind's advection of the waves is not linearized about; the waves' vertical advection of the basic momentum, `omega dU/dp`, is kept. Earth's Hadley wind is 1 to 3 m/s against subtropical westerlies of 10 to 30 aloft, a tenth of the zonal advection there but the whole of it near the equator, where Lee and others (2013) found it carries the northern monsoons' signal to the southern highs. It enters with a basic state derived from the energy balance, with `V dX/dy`, `v dV/dy`, `omega-bar dX/dp` and the terrain's `V dh/dy` lift. 2026-10-09, A1-3.

<a id="note-2586"></a>

- **Jablonowski and Williamson's jets have no trades (A1-3).** The benchmarks' realistic state is westerly at every level and latitude (zero on the equator), so Hoskins and Karoly's 15 N source puts its surface trough at -1 degree where theirs, on observed winter winds with low-level easterlies, is at -14; and Rodwell and Hoskins' descent at 35 N lies 5 to 10 degrees west of the heating (jets of 35 and 20 m/s) where theirs, on observed June to August winds, is 15 to 30 west, at 0.54 to 0.67 hPa/h against their 0.75 to 1. The 45 N trough and the super-rotation's trains, where the basic state is not the question, match. A climatological basic state with trades and the summer's subtropical easterlies aloft (or the energy balance's own) should be read against both before the coupled model is judged on its monsoons. 2026-10-09, A1-3.

<a id="note-2587"></a>

- **Three of the dry model's sources were not opened (A1-3).** Ting and Yu (1998) and Lee, Wang and Mapes (2009) were refused by their hosts in this chunk, so their damping figures are the review's and the A1a design's reading; Rodwell and Hoskins (1996), whose idealized heating's extent their 2001 paper cites, could not be found, so the benchmark's ellipse (10 by 20 degrees) is a choice, stated in `WaveBenchmarks`. Held and Suarez (1994) was read through the ClimateMachine implementation, as the review did. 2026-10-09, A1-3.

<a id="note-2589"></a>

- **The dry model's boundary layer and the diagnosed one differ by their drags (A1-4).** The surface wind is the pressure's drag balance at W2's drags (5.8 hours over the sea, from Holton and Hakim's cross-isobar angle), and the vertical motion at the layer's top is its convergence over the model's lowest layer (125 hPa at eight levels): the three are one boundary layer (`BoundaryLayerTest`). The dry model's own lowest layer is damped by the surface stress, `rho C_D |V| g / dp`, 1.4 days, and its own convergence at the same interface follows the diagnosed one at r = 0.46 to 0.54 and 0.28 to 0.54 of its size, 35 to 65 degrees on the four standard worlds. The diagnosed layer's Ekman pumping is the stronger of the two by about the ratio of the drags, and by Holton and Hakim's Ekman layer (`w = zeta (K / 2f)^(1/2)`) at K of 5 to 10 m2/s about two to three times too strong; the dry model's is nearer it. Before chunk 5 turns the vertical motion into rain, one drag for the layer: either the surface's angle carried by a thinner layer, or the stress's rate for the wind the march carries. 2026-10-09, A1-4. **At A1-5** one drag, the surface's bulk stress on the layer's mass at each cell's own speed, for both (`BoundaryLayer.surfaceDragPerSecond`); what is left between them is the entry "The model's lowest layer and the diagnosed layer, after one drag". 2026-10-10, A1-5.

<a id="note-2590"></a>

- **The prescribed basic state is not the season's (A1-4).** Jablonowski and Williamson's state is the same in both halves, westerly at every latitude down to the ground (8.4 m/s at 45 degrees at the surface), so the summer hemisphere's terrain makes stationary waves as strong as the winter's, and the trades' terrain is lifted by a westerly: three quarters of the eddy sea-level pressure is the terrain's (5.0 against the land and sea's 1.6 hPa root mean square, seed 42 July, 15 to 60 degrees). Its jets and the energy balance's agree in size: the thermal wind of the energy balance's own zonal-mean gradient from the ground to 250 hPa is 16 to 28 m/s at 30 to 60 degrees on seed 42 against the state's 19 to 26 (`BoundaryLayerTest`, *the prescribed jets*); deriving the state from the energy balance, trades and seasons and all, is the chunk after the moisture's. 2026-10-09, A1-4.

<a id="note-2591"></a>

- **The subtropical highs stand ten degrees poleward and five hectopascals high (A1-4).** On the three worlds at 1,024 rows the dry atmosphere closes four cells over the sea at 15 to 45 degrees in the six halves (`BoundaryLayerEarthTest`, a report): seed 42 July at 42.6 N, 1,032.8 hPa, prominence 16.5 hPa, basin position 0.56; seed 969495 July at 43.8 N, 1,031.8 hPa, 9.0, position 0.69; seed 7 January at 37.8 S, 1,031.6 hPa, 15.0, position 0.51 (the branch's pressure, the belts' zonal mean with W2's departure, closed two, at 0.09 and 0.80 of their basins, prominences 4.0 and 2.0). Nakamura and Miyasaka's July cells sit near 35 N in the basins' eastern portions over 1,020 hPa. The ridge is the belts', which migrate the full ten degrees with the thermal equator (the design's risk 2), and the cells are mostly the terrain's; no winter-hemisphere cell closes. Latent heat is chunk 5's. 2026-10-09, A1-4.

<a id="note-2592"></a>

- **One transient wind everywhere (A1-4).** The sea's evaporation and FAO-56's wind read the mean wind and the weather's gusts in quadrature, the gusts 4.23 m/s at every latitude (`BoundaryLayer.TRANSIENT_WIND_MPS`, from Archer and Jacobson's ocean mean and the belts' mean square), and land's 10 m wind is 0.58 of the sea's under the same weather (`LAND_ROUGHNESS_SHARE`). The storm tracks (chunk 7) should carry the transient part: Earth's is larger in the storm tracks and smaller in the trades. The ocean's stress reads the mean wind's `|V| V` alone, as the belts' always did. 2026-10-09, A1-4.

<a id="note-2599"></a>

- **No entrainment at the boundary layer's top (A1-5).** The one drag is the surface's bulk stress on the layer's mass (de Roode and Siebesma's 2020 mixed layer with `k_top` = 0); their entrainment of the free troposphere's momentum, Stevens and others' `w_e` of 1 cm/s over a 500 m layer, halves the tropics' Ekman pumping in their Figure 6. In the dry model it is a momentum exchange between the lowest level and the next; in the diagnosed layer a relaxation toward the model's next level's wind carried up. Tried as a doubled drag it did not settle the loop (below), which the cloud's base did. 2026-10-10, A1-5.

<a id="note-2600"></a>

- **The latent heating's base is the boundary layer's top, a level apart (A1-5).** Heated from the ground, the latent heating's half-sine put 29% of its peak on the 875 hPa interface, the top of the model's 125 hPa boundary layer, and the coupled loop did not settle: equatorial cells condensed four to five kilowatts a square meter (160 mm a day) under ascents of 50 to 75 mm/s, its residual standing at 5 to 9% for forty laps, relaxed or not. Started at the boundary layer's top (`BoundaryLayer.latentHeatingShape`) the heating's largest is 0.9 to 1.8 kW/m² and the ascent 7 to 18 mm/s. At eight levels the boundary layer is the lowest layer whole; Schumacher, Houze and Kraucunas's stratiform share cools below the melting level, which the half-sine does not carry. With finer levels the base should be the cloud's own (the lifting condensation level from the surface's humidity) and the profile their convective and stratiform pair. 2026-10-10, A1-5.

<a id="note-2602"></a>

- **The model's lowest layer and the diagnosed layer, after one drag (A1-5).** With the bulk stress the drag of both, the model's convergence at the layer's top stands 0.63 to 1.61 of the diagnosed layer's root mean square (`BoundaryLayerTest`, bar a factor of two; the regression 0.39 to 0.92, A1-4's 0.28 to 0.54), correlated at 0.56 to 0.67 in the subtropics and 0.46 to 0.58 at 35 to 65 degrees. What is left is the model's own: its lowest level carries the basic state's westerlies' advection, `m U / (a cos)`, as large as the drag for the terrain's waves, and its row's mean drag where the map takes each cell's. The beta term, which no drag sets, is as large as Ekman's at the deformation radius under the stress's drag, so the convergence's size moves less than the drags' ratio: A1-4's two drags read 0.58 to 1.10 in the same clause. A diagnosed layer with the basic state's advection along each row would close it. 2026-10-10, A1-5.

<a id="note-2603"></a>

- **The ocean's wettest band rains half of GPCP's (A1-5).** The open ocean's wettest two degrees take 1,471 mm a year pooled at 512 rows against GPCP's 2,922 (8 mm a day near 7 N), x0.50 (`RainAgainstEarthTest`, a known failure); in five-degree bands at 1,024 rows 4.0 mm a day within ten degrees of the equator on all three seeds, north of it on 42 and south on 969495 and 7. With it the convergence closure, on top of the ascent, stands nearer GPCP (1,735 against 1,437 mm; `MoistureBudgetTest`, a known failure); it stays off, since it would rain the convergence the ascent already condenses. The sea's evaporation (x0.73 of Earth's) is the band's supply and the marine air its cause (chunk 6). 2026-10-10, A1-5.

<a id="note-2605"></a>

- **The subtropical highs after the latent heat (A1-5).** Closed cells over the sea at 15 to 45 degrees at 1,024 rows (`BoundaryLayerEarthTest`): seed 969495 July 43.8 N, 1,030.6 hPa, prominence 9.0, basin position 0.72; seed 7 January 37.8 S, 1,030.4 hPa, 13.5, 0.51; none on seed 42 and none in a winter hemisphere (A1-4: three, at 37.8 to 43.8 degrees). The latent heat moved none nearer Nakamura and Miyasaka's 35 N: the ridge is the belts', and the prescribed basic state the same in both halves (the entry above). 2026-10-10, A1-5.

<a id="note-2606"></a>

- **The summer's inflow onto the subtropical coasts (A1-5).** Pooled over the four subtropical continents at 512 rows the warm half blows +0.06 m/s onshore and the cold half -0.78 (A1-4 +0.23 and -0.83; the bar +0.10; `PressureWindTest`, a known failure): seeds 7, 42 and 99 blow on in summer (+0.29, +0.21, +0.12) and seed 1234's equatorial continent off in both halves (-0.22, -0.45). 2026-10-10, A1-5.

<a id="note-2615"></a>

- **The atmosphere has no grid for a small world (M1).** `IsostasyTest`'s synthetic belt is a world 200 km across, and the coupled atmosphere, which its erosion's climate feed now runs, sizes its grid to one row there: `SphericalGrid` refuses fewer than two (`BoundaryLayer.wavesToKeep` builds it). The branch's deep runs named the climate, which does not reach the plates' classes, so the class had not run since the atmosphere was coupled. The planet's size is to be an input; the atmosphere's grid needs a floor of its own, or the test's world an atmosphere that is not the planet's. 2026-10-11, M1.

<a id="note-3978"></a>

- **Cold currents should suppress rain-out, not only pickup.** H4 scales the moisture march's
  over-sea pickup by sea-surface temperature, which is physically right and measurably tiny
  (-0.8% on a cold coast) because the march saturates before landfall. The Atacama and the Namib
  are as much the cold sea stabilising the air as less evaporation: over a coast washed by a cold
  current, scale the release rate down (a marine inversion) so the moisture passes inland. Guard
  on a subtropical west coast with a cold current: a coastal desert appears. 2026-09-12.
  Built as `ClimateConfig.marineInversion` by W3 and recorded as not delivered; with 4a's solved
  gyres the cold water is on the west coasts but mostly poleward of 35 degrees, and the inversion
  and the upwelling that makes Earth's cold coasts cold are chunk 4b's. 2026-09-26.

<a id="note-4057"></a>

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

<a id="note-4250"></a>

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

<a id="note-4263"></a>

- **The mid-latitude ocean is a degree or two cold and the pole two or three warm.** W1's third pass
  split the diffusivity into a Hadley cosine-squared and a storm-track Gaussian at 50 degrees, which
  moved the 45-60 band from 3-4 C below the reanalysis to within 1-2 and put the pole at -15.6
  against a nominal -20 and an ice edge at 60.4 N against Earth's 60. What is left is small and
  consistent: 11.2 C at 45 against about 12.5, 8.3 at 50 against 10, 5.0 at 55 against 7.5, and
  -13.1/-12.7 over land and sea at 80 against -15/-16. The shape between the storm track and the
  pole is the part still being carried by one Gaussian and one floor, and a transport read off the
  observed eddy flux rather than fitted to five latitudes would settle it. 2026-09-13, W1.

<a id="note-4271"></a>

- **A band has no internal geography.** `EnergyBalance` gives each latitude a land column and a sea
  column but nothing tells it that a band's land is an island in its sea, so a band that is one per
  cent island carries a fully continental land column. The map is saved from that by the marine
  blend — an island is entirely within reach of water and takes the sea column's year — but a large
  island in a wide ocean is a case where the two disagree, and a within-band exchange scaled by how
  broken up the band's land is would close it.

## Rainfall and evaporation

<a id="note-836"></a>

- **The moisture march's wind slant sits at its clamp over a quarter of the dry land (S1 Satellite
  look).** `ClimateResult.windMeridional` is held to one row a column (`maxSlantRowsPerCell`), and
  at 1,024 rows the dry land's |slant| reaches that clamp from its seventh or eighth decile on seeds
  969495, 7 and 42: wherever the meridional wind outruns the zonal one, the march carries its
  moisture along the grid's diagonal. The satellite style and the Winds view's arrows read the
  unclamped annual wind (`windEastwardMps`, `windSouthwardMps`) and are clear of it; whether the
  march's diagonal shows in the rain was not measured. 2026-10-13, S1 Satellite look.

<a id="note-900"></a>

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

<a id="note-923"></a>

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

<a id="note-946"></a>

- **More of what the land evaporates rains on land again than Earth's (W2d, recorded).** van der Ent
  and others' (2010) continents rain 57% of their evaporation back on land; the standard worlds rain
  0.70 of it on 6eb31400 and 0.73 once the root zone's store moved the dry half's return into the wet
  half, whose air rains on the land it crosses (`GroundReturnEarthTest`, x1.28, recorded). The
  precipitation recycling ratio stands inside Earth's band, 0.37 against 0.40. Not traced: the
  continents' size and shape against Earth's, and the summer peak's placement on the heat low, both
  keep the land's water over land. 2026-10-17, W2d.

<a id="note-962"></a>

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

<a id="note-975"></a>

- **The stationary waves' eddy winds still dry the land, now through the free troposphere (W2e,
  measured).** The eddy winds act at the levels above the boundary layer (690 to 810 hPa where D2
  measured them) and so, since W2e, on the free troposphere's water alone. Switched off alone on
  seeds 42, 969495 and 7 at 512 rows they raise the land's rain by 68, 62 and 143 mm and cut desert
  by 5.5, 9.0 and 9.8 points (to 1.3, 2.6 and 6.6%); D2 measured 6 to 10 points with them in the
  column's wind. Their divergence of the free troposphere's water out of the continents is what
  is left of the interiors' drought. 2026-10-17, W2e.

<a id="note-982"></a>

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

<a id="note-992"></a>

- **Fewer isolated wet spots than Earth's (W2e, recorded).** D2's measure (land raining over 500 mm
  and over twice the land 160 to 320 km round it) covers 0.0019 of the standard worlds' land at 512
  rows against 0.0067 of CRU's (`RainPlacementEarthTest`, x0.28, recorded); on 6d5257e2 x1.92, the
  round wet blobs over isolated high ground. Earth's are its isolated mountains and volcanoes; the
  march's lifted air rains only past its own condensation level and the column law no longer reads
  the ground's saturated column, so a lone peak with dry air round it rains little. Whether Earth's
  spots are windward slopes of lone peaks, which the climb read at 15 km could not hold at 512
  rows, was not measured. 2026-10-17, W2e.

<a id="note-1000"></a>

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

<a id="note-1015"></a>

- **The convergence closure rains what the boundary layer sends up at once (W2e, measured; off by
  default).** `ClimateConfig.convergenceRain` now rains the free troposphere's arriving water at its
  own faces' convergence. Switched on, on seeds 42, 969495 and 7 at 512 rows, it rains 128 to 203 mm
  a year of the land's water at once, the land rains 46 to 59 mm more and desert falls 3.3 to 7.2
  points, and over the tropical lowland the free troposphere holds 1 to 2 mm less (17.7 against 19.7
  on seed 42) and its law humidity reads 0.55 against 0.58. Off, the default, converging air builds
  the free troposphere's water and the law rains it, which is Bretherton's relation; no defect in
  the default world. Kept as the control. 2026-10-17, W2e.

<a id="note-1023"></a>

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

<a id="note-1034"></a>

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

<a id="note-1163"></a>

- **The pressure term and the interiors' rain (W2e, recorded).** The subtropical continents' summer
  coasts draw the wind on at +0.09 m/s pooled, a hundredth under the bar, seed 1234's equatorial
  continent blowing off its coasts in both halves (`PressureWindTest`, recorded; F1 read the same;
  -0.00 on TH1-2c's worlds, a tenth under);
  and the interiors' rain spreads as widely without the pressure term as with it, 1.433 against
  1.435, though its spread now stands within a factor of two of Earth's 0.853 (armed). Where the
  interiors rain is set more by the boundary layer's own return and climb than by the free
  troposphere's wind. Not traced. 2026-10-17, W2e.

<a id="note-1257"></a>

- **The column law over land and outside the tropics is assumed (W2b).** Bretherton, Peters and
  Back's relation is the tropical oceans' (a microwave retrieval that holds only over the sea);
  W2b rains every column by it. Read a relation between column humidity and rain over tropical land
  and in the extratropics before calibrating the land's rain further. 2026-10-16, W2b.

<a id="note-1261"></a>

- **The climb's condensation reads the moist adiabat at sea-level pressure (W2b).**
  `ColumnWater.upliftCondensationKgPerM3` takes Smith and Barstad's `C_w` at the standard sea level
  whatever the ground; the saturated column now starts at the ground's pressure. Small (the moist
  lapse rate at 70 kPa is a few percent under the sea level's at the same temperature). 2026-10-16, W2b. **Gone at
  W2e**: the climb's yield is the boundary layer's own, climbed from its condensation level's
  pressure up the moist adiabat (`ColumnWater.boundaryLayerLiftYield`). 2026-10-17, W2e.

<a id="note-1307"></a>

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

<a id="note-1322"></a>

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

<a id="note-1340"></a>

- **The air above the boundary layer blows the circulation's zonal wind (F1).** The column's
  vapor-weighted wind (`BoundaryLayer.columnWindMps`) holds the circulation's zonal wind up through
  every level above the boundary layer, with the waves' own departures, because the model carries no
  zonal mean of its own aloft but Jablonowski and Williamson's prescribed jets, whose lowest levels
  blow westerly where the trades blow easterly. The trades weaken and the westerlies strengthen with
  height on Earth; a thermal-wind profile from the energy balance's gradient, held by the
  angular-momentum-conserving wind in the deep tropics, is what would replace it. 2026-10-12, F1. Since W2e
  it is the free troposphere's own wind (`BoundaryLayer.freeTroposphereWindMps`), the boundary
  layer's water travelling on the surface wind. 2026-10-17, W2e.

<a id="note-1349"></a>

- **The land rains more after the column's wind (F1).** Pooled over seeds 42, 969495 and 7 at 1,024
  rows the land takes 1,046 mm against A1-6c's 1,026 (Earth 756), seed 42 1,154 against 1,242 and the
  others more, 1,030 against 940 and 954 against 895; the sea 749 against 745 (Earth 1,032). On
  A1-6c's worlds under the circulation by longitude, the column's meridional part alone moved the
  pooled land to 1,042 mm and its zonal part alone to 986: the moist inflow that rained at the
  convergence line now rains on its way. Not traced further. 2026-10-12, F1.

<a id="note-1355"></a>

- **A citation behind the march's holdable share (F1).** `MoistureMarch.HOLDABLE_SHARE`'s comment
  gives water vapor's scale height as "a shipboard survey of 1984 read 1.9 to 2.5 ... as Otarola and
  others 2011 report it". Otarola, Querel and Kerber (2011, arXiv:1103.3025, read) report the
  scale height from Antofagasta's 194 soundings of 2005, 1.5 to 2.3 km, and Armazones's median, 1.7 km,
  and name no shipboard survey. The figure stands; its source is to be found or the comment re-sourced
  (F1's column wind reads Kanemaru and Masunaga's AIRS figure, `BoundaryLayer.VAPOR_SCALE_HEIGHT_M`).
  2026-10-12, F1. **Gone at W2e**: the cap is the boundary layer's surface air's
  saturation and `HOLDABLE_SHARE` is deleted. 2026-10-17, W2e.

<a id="note-1393"></a>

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

<a id="note-1858"></a>

- **Land rain moves with the planet's size, wetter on a small one (K1).** With the conversion on
  the ground, seeds 42, 969495 and 7 at 256 rows rain 1.51 times as much on the land of a 6,000 km
  planet as on the 12,000 km one, and 0.94 times on a 24,000 km one (99.5th percentiles 1.32 and
  0.94). `PlanetWidthRainTest` holds the change within the seeds' own spread, 1.63. K2's figures
  for the Earth-sized default are in the entry below. 2026-10-05, K1.

<a id="note-1863"></a>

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

<a id="note-2506"></a>

- **The rain blur carries the sea's rain onto the coast (C1a).** The march's rain is box-blurred over 93.75 km after the march (`ClimateStage.RAIN_BLUR_RADIUS_KM`), sea and land together, and the sea's recorded rain is 4,100 mm. On the Earth-sized planet at 1,024 rows the blur raises the land's mean from 391, 317 and 465 mm to 445, 353 and 505, and the land within 250 km of the sea from 583 to 755 mm on seed 42. 2026-10-08, C1a. **Moot at C1b**: the sea rains about Earth's 1,030 mm now, and the blur is a conservative Gaussian on the sphere (`SphereBlur`). 2026-10-08, C1b.

<a id="note-2508"></a>

- **The desert and the dry belt are ruled along rows by two latitude-only fields (C1a).** Air is not carried across a circulation belt's edge (`ClimateStage.marchRun`), and on the Earth-sized planet five of the six seasonal rain fields' largest row-to-row steps over land, and the sixth's second, sit exactly on those edges, 40.0 and 70.0 degrees in the warm half and 20.0 and 50.0 in the cold, at 2.8 to 3.6 times the median step; the annual field keeps the step at 50 degrees on 969495 and 7. And the belt factor (`ClimateStage.latitudeBandAt`, sharpened 2.18 times for the seasons) is clamped at `MIN_BAND` over 28.6 to 50.0 degrees in the warm half and 8.7 to 30.1 in the cold, so over 28.6 to 30.1 both seasons' rain and ground return run at a twentieth and the annual rate rises fourfold within 1.6 degrees either side. The desert biome's longest edges straight along a row, 330 km at 27.6 S on seed 42, 257 km at 34.8 N on 969495 and 346 km at 27.8 N on 7, sit on that strip's edges or on its flanks, where the annual rate climbs from a twentieth at 30 degrees to 0.54 at 35. The geometry guard holds the biome edges to the zonal control's ratios, which admits both. 2026-10-08, C1a. **Eased at C1b**: water crosses the belts' edges on the eddies and on a meridional wind that falls to zero at every edge, and the belts' factor reaches its floor without a kink. At 1,024 rows on seeds 42, 969495 and 7 the annual rain's largest row step is 1.8 to 2.0 times its median against main's 3.4 to 4.0, the seasons' 1.8 to 2.7 against 3.5 to 5.3, and the 250 mm isohyet's straightest edge along a row 267 to 276 km against 470 to 505; the desert's straightest is 274 to 366 km against 257 to 346, longer on 969495, at 9.8 N (`RainGeometryTest`, whose bar is main's until Earth's raster is in the repository: the entry below). 2026-10-08, C1b.

<a id="note-2511"></a>

- **The march's misses against Earth, after C1b.** On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, weighted by area on the sphere, the march that closes its budget rains: land 913 to 1,316 mm against Earth's 756 (Trenberth and others 2007; 715 without Antarctica); open sea 851 to 1,178 against 1,032; the sea evaporates 1,301 to 1,472 against 1,143; the land returns 0.43 to 0.52 of its rain against 0.645; the atmosphere holds 19 mm against 24.7 and turns it over in 6.1 to 6.8 days against 8.9 (van der Ent and Tuinenburg 2017). Measured causes, not fixed (scope):
  - **The orographic term is most of the land's rain, and it grows with the grid.** `ClimateConfig.orographicStrength` rains a share of the column per step proportional to the climb, and a finer grid's rougher ground climbs more: 182 mm a year over the sphere at 256 rows on seed 42 against 363 at 1,024. It is the panel's knob and has no Earth source; the saturated column's own condensation on a climb (`ColumnWater`) is the thermodynamic half, and the two were meant to be measured against named ranges' windward-to-lee ratios before either moves.
  - **The land's return is low because its rain falls where it cannot be returned.** Half the land's rain falls where the potential evapotranspiration is under half the rain (windward coasts), where Budyko returns a quarter of it; Earth's land rain falls nearer a dryness of one. The same cause gave the C1a prototype's 0.30.
  - **The open sea evaporates too much because the column is dry.** The bulk formula reads the column's relative humidity as the surface air's; Earth's column holds about two thirds of its saturated water while its marine surface air stands near four fifths of saturation, so the surface deficit the formula sees is too large. A boundary-layer humidity from the column needs a vertical profile the march does not carry.
  - **The equatorial band.** The open ocean's zonal-mean rain peaks at 2,400 to 4,800 mm against GPCP's 2,920 (8 mm a day at 7 N; Adler and others), the column filling where the trades meet until it saturates. The convergence closure made it worse (6,800), and the moisture is carried on the surface wind where Earth's net column transport is the moisture-weighted wind's, smaller because the upper branch returns some of it.
  2026-10-08, C1b. **Superseded at C1b2**: the orographic term, the lifetime and the column's humidity at the sea are gone, and the misses that remain are the entry "The march's misses against Earth, after C1b2". 2026-10-09, C1b2.

<a id="note-2517"></a>

- **The dry edges' bar is main's, not Earth's (C1b).** The review asked for the straightest dry-region edge on Earth's own Koppen raster (Peel, Finlayson and McMahon 2007; Beck and others 2018) as the bar for `RainGeometryTest`, read at this grid's 19.6 km cells. The raster is not in the repository and was not downloaded in C1b; until it is, the clause holds the change to main's figures. Also not done: a shifted grid, which the generator has no setting for (1,000 rows stands in for one). 2026-10-08, C1b.

<a id="note-2518"></a>

- **The march's surface wind, its speed and its sun, all stand-ins (C1b).** The march carries water at the belts' 7.5 m/s east or west, with the belts' zonal speed constant up to their edges, so across an edge two air streams of different origin meet at full speed and the orographic term flips its windward side from one row to the next (the seasonal fields' pre-blur row steps of 4 to 6 at the edges). **The zonal wind closed at C1b2**: the belts' zonal wind is continuous through zero at each edge (`SurfaceBelts.zonalShare`) and the march carries water at each cell's own speed, so the reversal moves with the pressure field; what still draws rows is the entry "Fronts along the belts' factor". The land's potential evapotranspiration reads FAO-56's 2 m/s station mean for the wind at 2 m and Earth's land-mean transmissivity, 184.7 of 330.2 W/m² (Trenberth, Fasullo and Kiehl 2009), for the sun at the ground, so a desert's clear sky and a rainforest's cloud are the same. All three are the atmosphere's (the entry "Build the atmosphere"). 2026-10-08, C1b.

<a id="note-2519"></a>

- **The belts' factor's floor has no Earth source (C1b).** `ClimateStage.MIN_BAND`, a twentieth of the rain's lifetime under the subtropical high, was kept as it stood; C1a's design guessed it inside a Saharan column's turnover of 110 to 365 days against 8.9 and left the figures to be checked. Reached smoothly now. 2026-10-08, C1b.

<a id="note-2547"></a>

- **The marine inversion, re-measured on a march that takes its rain out (C1b).** `MoistureBudget.INVERSION_MEASURED_EFFECT` records 0.2% from the old march, a reservoir whose rate the lid held down; on a march that takes the rain out of the column the lid may bite, and `MoistureBudgetTest` prints the new figure. 2026-10-08, C1b.

<a id="note-2554"></a>

- **The march's misses against Earth, after C1b2.** C1b2 took out the three causes the entry "The march's misses against Earth, after C1b" measured: the column's rain is Bretherton, Peters and Back's (2004) relation to its relative humidity, so no lifetime is imposed; the sea evaporates against Dai's (2006) marine surface humidity, not the column's; and the climb condenses at Smith and Barstad's (2004) rate on the column's saturated share, with their two delays, so `orographicStrength` is gone. On the Earth-sized planet at 1,024 rows, seeds 42, 969495 and 7, on the sphere: land 471, 345 and 511 mm against Earth's 715 to 756; open sea 792, 822 and 708 against 1,032; the sea evaporates 872, 883 and 827 against 1,143; the land returns 0.68, 0.69 and 0.61 of its rain against 0.645; recycling 0.48, 0.46 and 0.44 against 0.40; the atmosphere holds 14.6 to 14.9 mm against 24.7 and turns it over in 7.8 to 8.4 days against 8.9, a result; desert 30.7, 39.9 and 39.4% of the land against Earth's BW 19.1 (Peel and others 2007). Measured causes, not fixed (scope):
  - **The sea evaporates a quarter less than Earth's** because the marine air stands at the sea's own temperature (the surface is 0.03 to 0.05 C over the air on average, where Earth's ocean is about a degree warmer than the air over it, which adds a fifth to the deficit the bulk formula sees) and the scalar wind is the belts' 7.5 m/s everywhere, where Earth's westerlies blow nearer 10. The column holds less water for it, and the sea and the land rain less.
  - **The land rains a third less than Earth's.** Bretherton's relation is the tropical oceans' monthly mean; over land the rain picks up at a lower column humidity and rises more gently (Ahmed and Schumacher's land against ocean; Schmidt and Hohenegger 2024 put the land's extra rain in the wetter tail of its humidity), and the extratropical land's rain is the storms' lifting, which a column-mean march has no term for. The land's columns run at 0.3 to 0.45 of their saturated water and rain little at that humidity; the climb's condensate is most of what they rain (152, 111 and 175 mm a year over the sphere against the column's own 16 to 24).
  - **The climb condenses on the column's saturated share, an assumption.** Smith and Barstad's source is for saturated flow; the march scales it by the column's water over what it holds at surface saturation (`MoistureMarch.HOLDABLE_SHARE`), so a column at half its holdable water condenses half the rate. Taken as the share of the time the flow is saturated; no source states it. Without the scaling the climb strips a dry column to nothing on every rise; with condensation only past surface saturation, the land rains 196 to 323 mm and 57 to 61% of it is desert (both measured at C1b2).
  - **The desert has not come back to the horse latitudes.** The desert's share of each band's land over its share of all land: 0 to 15 degrees x1.58, x1.27 and x0.90 (Earth x0.27), 15 to 45 x1.39, x1.37 and x1.56 (x2.05), 45 to 90 x0.25, x0.29 and x0.18 (x0.12); pooled over the audit's worlds at 512 rows 0 to 15 is x1.52, from C1b's x2.95. The belts' descent now slows every sink (the column's rain, the cloud's conversion and the convergence closure), as the brief asked; it is the deserts' total that moved, more than their place, because the land rains less everywhere. Without the descent on the cloud's conversion the bands read x2.06, x1.50, x1.00 / x1.18, x1.35, x1.54 / x0.13, x0.21, x0.12 and the desert 22.2, 32.6 and 33.3% (measured at C1b2), so the descent on the condensate does not place the desert either.
  - **The equatorial band.** The open ocean's wettest band takes 4,390 mm pooled at 512 rows against GPCP's 2,922; the convergence closure, switched on, takes 3,533, nearer (the entry "The convergence closure after C1b2").
  - **The march converges in 6 to 10 laps** to six thousandths of the land's rain, and costs 6.0 to 7.4 s a climate run at 1,024 rows against C1b's 3.9 to 5.8 and main's 2.3 to 2.9; the lag is the ground's return and the westward sweep's banking of what it trades across the zonal wind's reversals.
  2026-10-09, C1b2.

<a id="note-2563"></a>

- **The convergence closure after C1b2.** On the march whose column rains at its humidity, the shipped march over-rains the ocean's wettest band (4,390 mm pooled at 512 rows against GPCP's 2,922) and the closure, switched on, takes 3,533, inside a quarter of GPCP's: `MoistureBudgetTest`'s clause that the closure is the worse of the two is a C1b2 known failure, and its clause that the closure over-rains is armed. The closure stays off: it is still an assumed rate, rain at the air's convergence, and not continuity. 2026-10-09, C1b2.

<a id="note-2604"></a>

- **The tropics' land stays too dry (A1-5).** Desert by band at 1,024 rows x1.00/2.01/0.07, x0.77/1.60/0.20 and x0.59/1.74/0.18 on seeds 42, 969495 and 7 against Peel and others' x0.27/2.05/0.12: the subtropics are Earth's, the tropics carry two to four times Earth's share. The ITCZ's ascent reaches land at 7 to 18 mm/s but the trades' land between the thermal equator's two positions sits under the halves' descents in turn. Pooled at 512 rows 0 to 15 degrees x0.93 (`GeographyAuditTest`, C1b's known failure). 2026-10-10, A1-5.

<a id="note-2620"></a>

- **The land returns less of its rain than Earth's (M1).** The ground's return over the land's rain pools at 0.506 against Earth's 0.645, x0.78, past the quarter either way (`RainAgainstEarthTest`, armed at A1-5); 0.46 to 0.54 by seed, the land rain 734 to 1,005 mm. The pooled tropical desert band stands at x1.07 against Earth's x0.27 (`GeographyAuditTest`, recorded on both sides before, at C1b and at H1; the horse latitudes' clause is split from it again and asserted, as at H1); seed 7's cold-current coast, recorded at A1-5 as gone, is back but 78 km of it against the sample's 117 km (`CurrentFeedsRainTest`). 2026-10-11, M1.

<a id="note-4143"></a>

- **Faint rainfall banding at circulation-belt seams.** Seed 42's annual rainfall carries a visible
  horizontal band across the northern continent where two belts meet. A wind-band seam, worth a
  look when `buildWind` is next opened.

<a id="note-4277"></a>

- **Nothing falls at the pole, so the ice edge there is a threshold cutting a field two to three orders of magnitude too small.** With `BoxBlur`'s arithmetic repaired (X1b) the frozen mask on 969495 at 2048 still flips 209 times over rows 1975-1995 and columns 0-299, and the reason is no longer rounding: the provisional accumulation over that strip is **0.005 to 0.16 mm of water a year**, against the 21-23 mm measured at Vostok and Dome A that `SnowBalance` cites as the driest accumulation on Earth that sustains a sheet: 130 to 4,600 times under, the strip's top against Vostok's bottom and its bottom against Vostok's top. `SMALLEST_MEANINGFUL_BALANCE_MM` is 0.01 mm, so it falls *inside* that distribution instead of under it, and which polar cell carries ice is decided by a hundredth of a millimetre either way. Raising the floor would be fitting a threshold to a field that is wrong, so it was not touched. Where to look: the march's cold cap floors a parcel at `MIN_COLD_CAP` 0.15 of saturation and the polar band factor multiplies the rain rate, and between them a polar land cell records a rain of order 0.1 mm a year where the raw cold-half march delivers 0 to 5.7e-13 mm, which is nothing — a half-year that rains nothing at all over a continent is the thing to explain first. Beside it, the `TODO` entry above on the march's water conservation, whose cold-cap leak is in the same expression. Whoever opens it should re-measure the strip with `X1b`'s own table (the field-by-field median-crossing count over rows 1975-1995) and the ice share of land on the six audited seeds, which is 7.6% pooled at 512 against Earth's 10.1%. 2026-09-22, X1b.
