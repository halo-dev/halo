/// <reference types="vite-plus/client" />
/// <reference types="unplugin-icons/types/vue" />

export {};

import type { CoreMenuGroupId } from "@halo-dev/ui-shared";
import "vue-router";
import "axios";

declare module "*.vue" {
  import type { DefineComponent } from "vue";
  // eslint-disable-next-line
  const component: DefineComponent<{}, {}, any>;
  export default component;
}

declare module "vue-router" {
  import type { Component } from "vue";

  interface RouteMeta {
    title?: string;
    description?: string;
    searchable?: boolean;
    permissions?:
      | string[]
      | ((uiPermissions: string[]) => boolean | Promise<boolean>);
    core?: boolean;
    hideFooter?: boolean;
    menu?: {
      name: string;
      group?: CoreMenuGroupId;
      icon?: Component;
      priority: number;
      mobile?: boolean;
      /**
       * Expands the submenu only from its toggle button. When enabled, clicking
       * the item navigates without toggling, and the item's own route does not
       * expand it. A child route still expands it.
       */
      manualExpand?: boolean;
    };
  }
}

declare module "axios" {
  export interface AxiosRequestConfig {
    mute?: boolean;
  }
}
