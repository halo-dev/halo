import { describe, expect, it } from "vite-plus/test";
import { nextTick, ref } from "vue";
import { useSchemaData } from "../composables/use-schema-data";

describe("useSchemaData", () => {
  it("mirrors the form value without sharing the object", async () => {
    const value = ref<Record<string, unknown>>({ enable: false });
    const data = useSchemaData(value);

    expect(data.enable).toBe(false);

    // What `FormKitSchema` does with the data it receives.
    data.slots = {};
    expect(value.value).toEqual({ enable: false });

    value.value.enable = true;
    await nextTick();
    expect(data.enable).toBe(true);

    value.value = { enable: false, host: "smtp.example.com" };
    await nextTick();
    expect(data).toMatchObject({ enable: false, host: "smtp.example.com" });
  });
});
