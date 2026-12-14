import { stores } from "@halo-dev/ui-shared";
import { setLanguage, waitForLanguageReady } from "@/locales";

export async function setupInitialData() {
  const currentUserStore = stores.currentUser();
  const globalInfoStore = stores.globalInfo();
  const language = setLanguage();
  const currentUser = currentUserStore.fetchCurrentUser();
  const globalInfo = globalInfoStore.fetchGlobalInfo();

  try {
    await Promise.all([language, currentUser, globalInfo]);
  } catch (error) {
    // Global info may fail before the current user request finishes. Wait for
    // the latter so isAnonymous is settled before the application mounts.
    await Promise.allSettled([currentUser]);
    throw error;
  } finally {
    // API errors are reported through translated toasts, so the application
    // must not continue before the initial language load has settled.
    await waitForLanguageReady();
  }

  return currentUserStore;
}
