# The pipeline

What each stage of generation reads, what it writes, and who reads what it writes — so that a change
to one stage can be followed to everything it can move. Read from the code at `f08e3e3a`
(`WorldGenerationEngine.generate`, each stage's entry point, and every `world.<stage>.<field>` read
in `:worldgen` and `:cartography`); where this page and the code disagree, the code is right and
this page is stale.

Stages run in `GenerationStage` order. Each is reused only when its upstream result is the same
object (`===`) and every config section it reads is unchanged; those sections are listed in the
engine's guards, and `IncrementalReuseTest` holds them (conventions rule 12).

## Stages

| # | Stage (file) | Reads | Writes (result) | Read downstream by |
|---|---|---|---|---|
| 1 | Terrain (`TerrainStage.kt`) | `terrain`, `scale` | `normals`, `height` (0..1) | Plates (`height`); drawing: the normals view (`MapRasterizer`, `RasterAccelerator`) |
| 2 | Plates (`PlateStage.kt`; the tectonic history `TectonicHistory.kt` with `FibonacciSphere.kt`, `CrustParticles.kt` and `PlateMotion.kt`; the map passes `CrustMap.kt` and `BeltFields.kt`; `Isostasy.kt`) | terrain `height`; `tectonics`, `isostasy`, `seaLevel`, `scale`; `erosion.acceleration` for the map passes on the card | `height` (isostatic altitude), `upliftRateMmPerYear`, `plateId`, `boundaryDistance`, `nearestBoundaryClass`, `seafloorAgeMyr`, `crustAgeMyr`, `crustThicknessKm`, `orogenicExcessKm`, `orogenyKind`, `riftAgeMyr`, `continentalShare`, `rockErodibility`, the belts' window (`windowTectonicKm`, `windowWearKm`, `windowOnsetMyrAgo`, `exposureWindowMyr`), `plates` (each with its Euler pole) | Erosion (`height`, `upliftRateMmPerYear`, `rockErodibility` and the window, through `ErosionTectonics`); Landmarks (`boundaryDistance`, via the plate result); drawing: plate and boundary views (`plateId`, `boundaryDistance`, `nearestBoundaryClass`), the satellite surface (`SatelliteGround`: `crustAgeMyr`, and `height` against erosion's); the save (every field) |
| 3 | Erosion (`ErosionStage.kt`, `HydraulicErosion.kt`, `BeltErosion.kt` (the young belts' replay of their window before the rounds), `DeltaFan.kt`) | plate `height`, `upliftRateMmPerYear`, `rockErodibility`, the belts' window; `erosion`, `scale`, `isostasy`, `facetRouting`, `flatPotential`, `seaLevel`, `sea.lowstandMetres`; with the climate feed on, also `climate`, `ocean`, `vegetation` | `height` | Sea level (`height`); the geometry guard's deposition layers through `LayerCapture`; drawing: the satellite surface's sediment (`SatelliteGround`, against the plate `height`) |
| 4 | Sea level and ice (`SeaLevelStage.kt`, `LittoralGrading.kt`, `DrownedValleys.kt`, `GlaciationStage.kt`, `IceSheet.kt`) | erosion `height`; `seaLevel`, `sea`, `facetRouting`, `flatPotential`, `glaciation`; with glaciation on, `climate` (and `ocean` with the snow balance) | `relativeElevation` (0 at the shoreline, ice troughs cut in), `isLand`, `landCellCount`, `shorelineHeight` | Every later stage (`isLand`, `relativeElevation`, `landCellCount`); drawing: the coast (`CoastLine`, also `relativeElevation` for where the shoreline lies between two cells, and `Shoreline`), relief, isobaths, the narrow sea, data export (`MapRasterizer`, `RasterAccelerator`, `NarrowSea`, `RiverSelection`, `DataExport`) |
| 5 | Ocean (`OceanStage.kt`, `OceanCirculation.kt`, `OceanHeat.kt`) | sea result; `ocean`, `climate` (the seasonal circulation's wind, `HadleyCirculation` through `ClimateStage.beltWindOfRows`, and the boundary layer's wind over the ocean's own anomaly through `ClimateStage.atmosphere`) | `velocityX`, `velocityY`, `temperature`, `anomaly` (sea surface, °C) | Climate (`anomaly`: the marine inversion, the maritime temperatures and the boundary layer's shallow heating); Nations (`anomaly`); drawing: currents (`velocityX/Y`) and the sea temperature anomaly view (`anomaly`) |
| 6 | Climate (`ClimateStage.kt`, `EnergyBalance.kt`, `HadleyCirculation.kt`, `SurfaceBelts.kt`, `BoundaryLayer.kt` and `AtmosphereCoupling.kt` with `StationaryWaveModel.kt`, `ZonalBasicState.kt`, `AtmosphereLevels.kt`, `WaveDamping.kt`, `PressureWind.kt`, `SphericalGrid.kt`, `SphericalOperators.kt` and `AtmosphereRemap.kt`, `MoistureMarch.kt`, `ColumnCrossing.kt`, `ColumnWater.kt`, `SurfaceEvaporation.kt`, `SphereBlur.kt`, `MoistureBudget.kt`, `SnowBalance.kt`, `VegetationDensity.kt`) | sea result, ocean result; `climate`, `vegetation` | `temperature`, `summer/winterTemperature` (each place's warmest and coldest month), `july/januaryTemperature`, `precipitation` (0..1), `julyHalf/januaryHalfPrecipitation` (April to September, October to March), `precipitationMm`, `windDirection`, `windMeridional`, `windEastward/SouthwardMps` (the annual surface wind, unclamped), `julyHalf/januaryHalfSeaIce`, `biome`, `vegetationDensity`, `permafrost`, `potentialEvapotranspirationMm`, `openWaterEvaporationMm` | Erosion's feed and Rivers (`precipitationMm` and `potentialEvapotranspirationMm` through `Runoff`, `openWaterEvaporationMm` for the lakes; `summer/winterTemperature`); Nations' runoff (`precipitationMm`, `potentialEvapotranspirationMm`); Nations (`biome`, `precipitationMm`); Cultures (`temperature`, `precipitation`, `biome`); Landmarks (`temperature`, `biome`); drawing: every climate view, the biome fill and ice (`MapRasterizer`, `RasterAccelerator`), the land tint (`ClimateTint`: `biome`, `temperature`, `precipitationMm`, `vegetationDensity`), the satellite surface (`SatelliteGround`: those, `summer/winterTemperature` and `windEastward/SouthwardMps`), data export (`biome`) |
| 7 | Rivers and lakes (`RiverStage.kt`, `ChannelInitiation.kt`, `LakeWaterBalance.kt`, `RiverWidth.kt`, `FlowRouting.kt`, `SeaChannels.kt`) | sea result, climate result; `rivers`, `lakes`, `facetRouting`, `flatPotential` | `filledElevation`, `flowAccumulation`, `flowTarget`, `rivers`, `lakes` | Nations (`flowAccumulation`, through `BasinPartition`); Cultures (through `BasinPartition`); Landmarks; drawing: lakes (`MapRasterizer`, `RasterAccelerator`), the drawn rivers (`RiverSelection` chooses them, `MapRasterizer` inks them at `RiverPen`'s widths), the satellite surface (`SatelliteGround`: `playa`, `flowAccumulation`), the save (`WorldCodec`) |
| 8 | Realms (`NationStage.kt`, `BasinPartition.kt`, `BasinRealms.kt`, `Atlas.kt`) | sea, climate, rivers and ocean results; `nations` | `nationId`, `nations`, `habitability` | Landmarks (`nationId`, `habitability`); drawing: borders and realm fills (`nationId`), data export, the interface's realm list (`nations`) |
| 9 | Peoples (`CultureStage.kt`) | sea, climate and rivers results — not the realms; `cultures` | `cultureId`, `cultures` | drawing: peoples' borders (`cultureId`), the cartouche (`cultures`) |
| 10 | Landmarks (`LandmarkStage.kt`) | sea, climate, rivers, plates and realms results; `landmarks` | `landmarks` | drawing: map symbols (`MapRasterizer`), the save |

Every result is also written whole by the save (`WorldSections.kt`, `WorldCodec.kt`), so a new or
renamed field is a format change (conventions rule 11).

## Loops: a stage run early, inside another

The pipeline is a straight line except where a stage needs an answer only a later stage gives. It
then runs a provisional copy of that later stage, and nothing outside the stage sees the copy.

- **Erosion runs the climate.** With `erosion.climateFeed` on, `HydraulicErosion.provisionalWeather`
  cuts a provisional sea level (`SeaLevelStage.percentileCut`) and runs the whole climate
  (`ClimateStage.generateWithSeasonalMm`) over a still ocean (`OceanStage.withoutCurrents`), then
  cuts with that rain. It does so three times: on the weathered uplift, for the young belts' replay
  (`BeltErosion`); on the ground the replay leaves, for the first half of the rounds; and halfway
  down, for the rest, each run after the first starting where the one before it settled. A world
  with no belts to replay skips the second. So a change to the climate, ocean or vegetation code or
  settings moves the terrain itself, and through it everything below.
- **Sea level runs the climate for the ice.** With glaciation and `climate.snowBalance` on, the
  engine runs `ClimateStage.provisionalSnowBalance` on the freshly cut sea over a still ocean, and
  `GlaciationStage` decides the ice from it and carves `relativeElevation`. Glaciation also reads
  `ClimateStage.buildTemperature` directly.
- **The ocean reads the climate's code.** `OceanStage` builds its surface temperature with
  `ClimateStage.buildTemperature` and `zonalClimate`, and its wind stress from the two halves'
  circulations (`HadleyCirculation`, their `|V| V` averaged) and the boundary layer (`ClimateStage.atmosphere`, `BoundaryLayer`), all before the real climate
  runs. The ocean's is the dry atmosphere, without the rain's latent heat, solved in rounds with the
  sea under it: the first round's boundary layer reads the energy balance and the sea result over a
  sea at its latitudes' temperatures, and each round after reads the anomaly the round before left,
  its shallow heating relaxing the lower troposphere toward the water's departure, until the anomaly
  settles (`OceanStage`, `MAX_AIR_SEA_ROUNDS`). The climate solves its own, over the same anomaly,
  coupled to the march: between the march's laps the latent heat of each lap's condensation heats the
  atmosphere, whose wind and vertical motion the next lap reads (`AtmosphereCoupling`), until both the
  heating and the land's rain settle. Every climate run in a generation, the provisional ones
  included, couples; the provisional ones run over a still ocean, with no anomaly.
- **Each of the erosion's weathers after the first starts where the one before it settled.** Its
  coupled loop starts from that run's settled heating and the march's ground return and water in
  flight (`ClimateStage.WarmStart`), all inside the erosion stage, which makes every one of them
  afresh whenever it runs; the loop's own test still decides when it stops. The ice's provisional climate and the finished one start cold, so a
  stage rerun on a world read from a file makes the same world as a fresh generation (docs/TODO.md).
- **Both provisional climates have the currents off.** The real ocean exists only from stage 5 on;
  erosion and glaciation never see it.
- **Isostasy is solved three times.** Plates (`Isostasy.Columns`), erosion and glaciation
  (`Isostasy.Flexure`) each flex the plate under what they add or remove.

## Downstream reach, in short

- Terrain → plates → erosion → sea level → ocean → climate → rivers → realms and peoples →
  landmarks → drawing. Anything in the first four moves every later stage and every drawn layer.
- A change to the **climate's code** reaches further than its stage: through erosion's feed and the
  ice it moves the ground, the coast and the sea, and so the ocean, then the real climate, and
  everything after.
- A change to **routing** (`FlowRouting`, `FlatRouting`, `facetRouting`, `flatPotential`) moves
  erosion, the sea level's outlet pass, glaciation and the rivers.
- **Peoples do not depend on realms**; landmarks do. A realm-only change moves realms, landmarks and
  the drawing of both, and nothing else.
- The drawing reads only these results and `LayerCapture` (the deposition and ice layers the
  geometry guard reads in `MapLayers`, `cartography/src/jvmTest`); it writes nothing back.

## What a change moves in the tests

A generation change moves the world fingerprint (`WorldFingerprintTest` prints digests by branch),
the render records (`RecordedRenders.kt`), the geometry census (`GeometryExpectations.kt`) and the
known failures' signatures.

While `recordedFigures=moving` stands in `gradle.properties`, none of these stops a run. Each is
listed at the foot of its task's output and in `<module>/build/known-failures/<task>.txt`:

- `MOVED`: a known failure's figures, a census place or a drawing's hash, old value and new;
- `MOVED AND SPREAD`: a known failure on a seed not recorded, or on more of them. Read these first;
- `NO LONGER FAILS`: a known failure whose clause passes, and is to be armed.

Read that list at the end of each piece of work: a known failure that has become worse fails nothing
while the figures may move, and so does the same failure on another world. A bar missed by a clause
that is not a known failure, a known failure that lists a new kind of violation, a determinism or save check, and an artifact on a layer and
detector no finding names (`GeometryFindings.kt`), or whose finding was cleared, fail as ever.

Before a release the figures are held exactly again, and the build refuses a release version until
they are. Run the everyday and deep tiers with `-Precord`, then `./gradlew :worldgen:applyPinRecords`,
review the diff, arm by hand every clause reported as fixed, re-take by hand the ground digests in
`OceanLeavesTheGroundTest`, which record mode does not rewrite, and set `recordedFigures=exact`; see
`PinRecords.kt` in `worldgen/src/sharedTestSupport`.

The standard worlds are the default planet's, Earth's 40,075 km round (docs/DESIGN_LEDGER.md, K2).
A guard that measures an operator or a drawing constant at the cell size it was set on builds its
worlds on `CalibrationPlanet` (the same shared test support), the 12,000 km planet with fourteen
plates the default was until K2, and says so beside it. Those worlds are generated by the same code,
so a generation change moves them too, and their figures are re-recorded with the rest.

## Which deep tests a change calls for

Every run of `jvmTest` is the everyday tier: standard worlds only (default settings, 512 rows or
fewer, one grid per seed). The deep tier — each class's own variants for an on/off control, grid
comparisons, worlds of 1,024 rows or more — runs with `deepTest`, by stage. The application makes
one grid, 1,024 rows (docs/DESIGN_LEDGER.md, G1), so a grid comparison there reports its figures
under `CROSS-GRID` rather than failing; the worlds of 1,024 rows are the application's own.

    ./gradlew :worldgen:deepTest :cartography:deepTest :desktop:deepTest -Pstages=<stages>

`-Pstages` takes the stages below, and adds every stage each reaches by the table above and the
loops (climate and ocean reach back to erosion and the sea level), with `engine` and `drawing`
always. Without it, every deep class runs. With `-PstagesAlone` as well, only the stages named run,
nothing they reach and `engine` and `drawing` only if named: that is for splitting the whole tier
between machines (the nightly workflow does), not for following a change. The nightly runs the
whole tier each night. What to name, by where the change is:

| A change to | `-Pstages=` |
|---|---|
| `TerrainStage.kt`, `noise/`, `math/` (shared by most stages), `concurrent/` | `terrain` (reaches every stage) |
| `PlateStage.kt`, `Isostasy.kt` (also solved in erosion and glaciation) | `plates` |
| `ErosionStage.kt`, `HydraulicErosion.kt`, `DeltaFan.kt`, `GroundSteps.kt`, `Runoff.kt` | `erosion` |
| Routing: `FlowRouting.kt`, `FlatRouting.kt`, `facetRouting`, `flatPotential` | `erosion` (reaches the sea level, the ice and the rivers) |
| `SeaLevelStage.kt`, `LittoralGrading.kt`, `DrownedValleys.kt`, `WaterTopology.kt`, `GlaciationStage.kt`, `IceSheet.kt` | `sea` |
| `OceanStage.kt`, `OceanCirculation.kt`, `OceanHeat.kt` | `ocean` (reaches back to erosion through the climate feed) |
| `ClimateStage.kt`, `EnergyBalance.kt`, `HadleyCirculation.kt`, `LocalCirculation.kt`, `SurfaceBelts.kt`, `BoundaryLayer.kt`, `AtmosphereCoupling.kt`, `StationaryWaveModel.kt`, `ZonalBasicState.kt`, `AtmosphereLevels.kt`, `WaveDamping.kt`, `math/ComplexBlockTridiagonal.kt`, `math/SymmetricEigen.kt`, `PressureWind.kt`, `SphericalGrid.kt`, `SphericalOperators.kt`, `AtmosphereRemap.kt`, `MoistureMarch.kt`, `ColumnCrossing.kt`, `ColumnWater.kt`, `SurfaceEvaporation.kt`, `SphereBlur.kt`, `MoistureBudget.kt`, `SnowBalance.kt`, `VegetationDensity.kt` | `climate` (reaches back to erosion and the ice) |
| `RiverStage.kt`, `ChannelInitiation.kt`, `LakeWaterBalance.kt`, `RiverWidth.kt`, `SeaChannels.kt` (also read by the drawing's `NarrowSea`) | `rivers` |
| `NationStage.kt`, `BasinPartition.kt`, `BasinRealms.kt`, `Atlas.kt`, `NameForge.kt` | `realms` (`NameForge` is read by peoples and landmarks too: add `peoples`) |
| `CultureStage.kt` | `peoples` |
| `LandmarkStage.kt` | `landmarks` |
| `WorldGenerationEngine.kt`, `PartialWorld.kt`, the stage guards | `engine` |
| A default in `WorldGenConfig.kt` | the stage whose section it is: a default moves the standard worlds, so the everyday tier sees it too |
| `:cartography`'s drawing, `:desktop`'s rendering and export | `drawing` |
| `:desktop`'s erosion or ocean accelerator on the card | `erosion` or `ocean` (their deep classes skip without a card) |
| `:desktop`'s atmosphere remapping on the card (`GpuAtmosphere`) | none: `GpuAtmosphereTest` is everyday, and skips without a card |
| The shared test support (`SharedWorlds`, `WorldFile`, `WorldDiskCache`) | none: `WorldDiskCacheTest` is everyday |

The dry stationary-wave model (`StationaryWaveModel.kt`, `ZonalBasicState.kt`, `AtmosphereLevels.kt`,
`WaveDamping.kt`, with `math/ComplexBlockTridiagonal.kt` and `math/SymmetricEigen.kt`) is read by the
boundary layer (`BoundaryLayer.kt`) since A1-4, so a change to it moves every world: it is the climate's,
and `-Pstages=climate` (docs/DESIGN_LEDGER.md, A1-4). Its own tests are `StationaryWaveModelTest`,
`StationaryWaveBenchmarkTest` and `BoundaryLayerTest`, everyday, and `StationaryWaveReport`,
`StationaryWaveCostTest` and `BoundaryLayerCostTest` in the audit tier.

Any change to the generator's code also empties the world cache for the next run (its key is a hash
of the compiled classes), so the first everyday run after one generates its standard worlds afresh.

The world cache is one directory for every checkout and worktree on the machine,
`~/.cartogenesis/world-cache`, so a worktree on a commit another has already tested reads its worlds
rather than generating them. Its key keeps different code apart, and worktrees with different code
may run their tiers at the same time (docs/DESIGN_LEDGER.md, WC1). The settings:

| Gradle property | Default | What it sets |
|---|---|---|
| `-PworldCacheDirectory=<path>` | the environment's `CARTOGENESIS_WORLD_CACHE`, else `~/.cartogenesis/world-cache` | where the cache lives |
| `-PworldCacheGigabytes=<n>` | 20 | the cap over every checkout's code together; past it the least recently used worlds go, the running code's standard worlds last |
| `-PworldCacheStaleDays=<n>` | 3 | at a test JVM's first use of the cache, every other code's worlds unused this long go |
| `-PworldCache=off` | on | generates every world, for a run that should not trust the cache |

`./gradlew clearWorldCache` empties the shared cache (and the `build/world-cache` a checkout kept
before it was shared); `./gradlew clearWorldCacheStale` removes only the stale code's worlds.
