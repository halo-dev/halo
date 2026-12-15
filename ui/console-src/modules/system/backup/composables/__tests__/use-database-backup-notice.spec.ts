import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { defineComponent } from "vue";
import {
  DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY,
  useDatabaseBackupNotice,
} from "../use-database-backup-notice";

function mountNotice() {
  let state!: ReturnType<typeof useDatabaseBackupNotice>;
  const Host = defineComponent({
    setup() {
      state = useDatabaseBackupNotice();
      return () => null;
    },
  });

  mount(Host);

  return state;
}

describe("useDatabaseBackupNotice", () => {
  beforeEach(() => {
    localStorage.removeItem(DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY);
  });

  it("shows the notice until it is acknowledged", () => {
    const { visible, acknowledge } = mountNotice();

    expect(visible.value).toBe(true);

    acknowledge();

    expect(visible.value).toBe(false);
    expect(localStorage.getItem(DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY)).toBe(
      "true"
    );
  });

  it("does not show the notice again after acknowledgment", () => {
    mountNotice().acknowledge();

    expect(mountNotice().visible.value).toBe(false);
  });

  it("shows the notice when only an older acknowledgment is stored", () => {
    localStorage.setItem("halo:backup:database-notice-acknowledged", "true");

    expect(mountNotice().visible.value).toBe(true);
    expect(DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY).toBe(
      "halo:backup:database-notice-acknowledged:v1"
    );
  });
});
