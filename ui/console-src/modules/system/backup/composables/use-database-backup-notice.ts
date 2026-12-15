import { useStorage } from "@vueuse/core";
import { ref } from "vue";

export const DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY =
  "halo:backup:database-notice-acknowledged:v1";

export function useDatabaseBackupNotice() {
  const acknowledged = useStorage(
    DATABASE_BACKUP_NOTICE_ACKNOWLEDGED_KEY,
    false,
    undefined,
    {
      flush: "sync",
      writeDefaults: false,
    }
  );
  const visible = ref(!acknowledged.value);

  function acknowledge() {
    acknowledged.value = true;
    visible.value = false;
  }

  return { visible, acknowledge };
}
