import { describe, expect, it, vi } from "vite-plus/test";
import type { RouteRecordRaw } from "vue-router";

vi.mock("@console/layouts/BasicLayout.vue", () => ({
  default: { name: "BasicLayout" },
}));

import attachmentsModule from "../module";

describe("attachments module", () => {
  it("registers the attachments page as searchable", () => {
    const route = attachmentsModule.routes?.[0] as RouteRecordRaw | undefined;

    expect(route?.path).toBe("/attachments");
    expect(route?.meta?.searchable).toBe(true);
  });
});
