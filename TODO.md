# TODO

## 6.4.0 — Stage graph for large packs

### Edges
- [ ] **Fix curved edges.** `GraphRenderer.buildBezier` offsets its control points only
      horizontally by `(tx - fx) / 2`, so an edge to a stage in the same column collapses into a
      straight vertical line through everything in between, and an edge pointing left becomes an
      S-curve that cuts across nodes. Scale the offset with the overall distance and give
      backward edges a proper arc.
- [ ] **Segment count by length.** `BEZIER_SEGMENTS` is a fixed 16, which makes long curves angular.
- [ ] **Bundle edge ends.** Edges into the same target merge shortly before it and arrive with a
      single arrowhead; edges from the same source share a trunk.
- [ ] **New routings:** `ORTHOGONAL_ROUNDED` (elbows with a radius) and `METRO` (horizontal with
      45° transitions).
- [ ] **Edge colour mode:** by state (today), by source stage (its border colour), or a gradient
      from source to target.
- [ ] **Hover modes:** `ONLY_ON_HOVER` (edges hidden otherwise) and `CHAIN` (the whole
      prerequisite chain), next to today's `HIGHLIGHT` / `NOTHING` in `Look.HoverLines`.
- [ ] **Edges under captions:** a line arriving from below runs under the caption band of its
      target, and its arrowhead ends up hidden there. End such lines at the band, or draw the
      band behind the lines.
- [ ] **Stub long edges:** past a configurable length, draw only a short stub with its arrow and
      the full line on hover.

### View
- [ ] **Level of detail by zoom:** below one threshold hide captions, below another hide the
      item icons too; edges get thinner and fainter. Thresholds in the look editor.
- [ ] **Minimap:** corner selectable, can be toggled; the visible area is a frame, click or drag
      to jump.

### Groups
- [ ] **Stage groups (lanes):** name, optional background band with a label at the left edge,
      default style preset for new members, auto layout keeps each group in its own row.
- [ ] **Collapse groups:** a collapsed group is drawn as one node, its edges bundled.

## Multiloader (1.21.1)
- [ ] Merge `neoforge-1.21.X` and `fabric-1.21.X` into one project with `common`, `neoforge`
      and `fabric` subprojects, without Architectury, laid out like JEI / the MultiLoader
      template (plain Gradle, ModDevGradle for NeoForge, Loom for Fabric, services via
      `ServiceLoader`).
- [ ] Once the merged project builds and runs on both loaders, make `1.21.1` the default branch
      on GitHub (ask first).
