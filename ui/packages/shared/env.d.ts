/// <reference types="vite-plus/client" />

export {};

import type { Component } from "vue";
import type { CoreMenuGroupId } from "./src/types/menus";

declare module "vue-router" {
  interface RouteMeta {
    title?: string;
    searchable?: boolean;
    permissions?: string[];
    core?: boolean;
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
