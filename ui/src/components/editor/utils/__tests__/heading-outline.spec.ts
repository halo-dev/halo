import { describe, expect, it } from "vite-plus/test";
import { assignHeadingDepths } from "../heading-outline";

describe("assignHeadingDepths", () => {
  it("treats the shallowest heading as the root", () => {
    expect(
      assignHeadingDepths([
        { level: 3, text: "A" },
        { level: 3, text: "B" },
        { level: 4, text: "C" },
      ])
    ).toEqual([
      { level: 3, text: "A", depth: 0 },
      { level: 3, text: "B", depth: 0 },
      { level: 4, text: "C", depth: 1 },
    ]);
  });

  it("does not leave gaps for skipped levels", () => {
    expect(
      assignHeadingDepths([
        { level: 2, text: "A" },
        { level: 4, text: "B" },
        { level: 5, text: "C" },
      ])
    ).toEqual([
      { level: 2, text: "A", depth: 0 },
      { level: 4, text: "B", depth: 1 },
      { level: 5, text: "C", depth: 2 },
    ]);
  });

  it("returns to the correct parent when the level decreases", () => {
    expect(
      assignHeadingDepths([
        { level: 1, text: "A" },
        { level: 2, text: "B" },
        { level: 3, text: "C" },
        { level: 2, text: "D" },
        { level: 4, text: "E" },
      ])
    ).toEqual([
      { level: 1, text: "A", depth: 0 },
      { level: 2, text: "B", depth: 1 },
      { level: 3, text: "C", depth: 2 },
      { level: 2, text: "D", depth: 1 },
      { level: 4, text: "E", depth: 2 },
    ]);
  });

  it("handles a document that starts deeper and then jumps to the top level", () => {
    expect(
      assignHeadingDepths([
        { level: 4, text: "A" },
        { level: 5, text: "B" },
        { level: 2, text: "C" },
        { level: 3, text: "D" },
      ])
    ).toEqual([
      { level: 4, text: "A", depth: 0 },
      { level: 5, text: "B", depth: 1 },
      { level: 2, text: "C", depth: 0 },
      { level: 3, text: "D", depth: 1 },
    ]);
  });

  it("returns an empty array when there are no headings", () => {
    expect(assignHeadingDepths([])).toEqual([]);
  });
});
