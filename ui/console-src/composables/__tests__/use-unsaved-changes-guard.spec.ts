import { getNode } from "@formkit/core";
import { defaultConfig, plugin as FormKit } from "@formkit/vue";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { flushPromises, mount } from "@vue/test-utils";
import { cloneDeep } from "es-toolkit";
import { describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, nextTick, ref, type Ref } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import { verificationForm } from "@/formkit/inputs/verify-form";
import { useSchemaData } from "../../modules/system/settings/composables/use-schema-data";
import { useUnsavedChangesGuard } from "../use-unsaved-changes-guard";

vi.mock("@/locales", () => ({
  i18n: { global: { t: (key: string) => key } },
}));

const FORM_ID = "test-form";

const schema = [
  {
    $formkit: "checkbox",
    name: "enable",
    label: "Enable",
    value: false,
  },
  {
    $formkit: "verificationForm",
    if: "$enable",
    label: "Verify",
    children: [
      {
        $formkit: "text",
        name: "username",
        label: "Username",
      },
      {
        $formkit: "text",
        name: "host",
        label: "Host",
      },
    ],
  },
];

const savedValue = {
  enable: true,
  username: "user",
  host: "smtp.example.com",
};

async function mountForm() {
  const formValue = ref<Record<string, unknown>>(cloneDeep(savedValue));
  let isDirty: Ref<boolean> | undefined;

  const Page = defineComponent({
    setup() {
      const schemaData = useSchemaData(formValue);
      const guard = useUnsavedChangesGuard(FORM_ID);
      isDirty = guard.isDirty;
      guard.markSaved(formValue.value);

      return { formValue, schema, schemaData };
    },
    template: `
      <FormKit
        id="test-form"
        v-model="formValue"
        name="test-form"
        type="form"
        :actions="false"
        :preserve="true"
      >
        <FormKitSchema :schema="schema" :data="schemaData" />
      </FormKit>
    `,
  });

  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/", component: Page }],
  });
  await router.push("/");
  await router.isReady();

  const wrapper = mount(
    { template: "<RouterView />" },
    {
      global: {
        directives: {
          tooltip: {},
          "close-popper": {},
        },
        plugins: [
          router,
          createI18n({ legacy: false, locale: "en", messages }),
          {
            install(app) {
              app.use(FormKit, defaultConfig({ inputs: { verificationForm } }));
            },
          },
        ],
      },
    }
  );

  await flushPromises();
  await getNode(FORM_ID)?.settled;
  await nextTick();

  return { wrapper, isDirty: isDirty as Ref<boolean> };
}

describe("useUnsavedChangesGuard", () => {
  it("keeps a mounted form clean when the saved value was marked first", async () => {
    const { wrapper, isDirty } = await mountForm();

    expect(wrapper.find('input[name="username"]').exists()).toBe(true);
    expect(isDirty.value).toBe(false);
    wrapper.unmount();
  });

  it("tracks edits after the form settled", async () => {
    const { wrapper, isDirty } = await mountForm();

    await wrapper.get('input[name="username"]').setValue("changed");
    await nextTick();

    await vi.waitFor(() => expect(isDirty.value).toBe(true));
    wrapper.unmount();
  });
});
