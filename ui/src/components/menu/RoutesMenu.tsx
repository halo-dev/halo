import { VMenu, VMenuItem, VMenuLabel } from "@halo-dev/components";
import type { MenuGroupType, MenuItemType } from "@halo-dev/ui-shared";
import type { Component, PropType } from "vue";
import { Fragment, computed, defineComponent, useId, watch } from "vue";
import { useI18n } from "vue-i18n";
import type { RouteLocationMatched } from "vue-router";
import { useRoute, useRouter } from "vue-router";
import { useSidebarGroupCollapse } from "@/composables/use-sidebar-group-collapse";

const RoutesMenu = defineComponent({
  name: "RoutesMenu",
  props: {
    menus: {
      type: Object as PropType<MenuGroupType[]>,
      required: true,
    },
    ariaLabel: {
      type: String,
      default: undefined,
    },
    collapsed: {
      type: Boolean,
      default: false,
    },
  },
  emits: ["select"],
  setup(props, { emit }) {
    const route = useRoute();
    const { push, resolve } = useRouter();
    const menuId = useId();
    const { isGroupCollapsed, toggleGroup, expandGroup } =
      useSidebarGroupCollapse();

    const openIds = computed(() => {
      return route.matched.map((item: RouteLocationMatched) => item.path);
    });

    function isItemActive(item: MenuItemType): boolean {
      return (
        openIds.value.includes(item.path) ||
        (item.children?.some(isItemActive) ?? false)
      );
    }

    watch(
      [() => route.path, () => props.menus],
      () => {
        props.menus.forEach((menu) => {
          if (menu.items?.some(isItemActive)) {
            expandGroup(menu.id);
          }
        });
      },
      { immediate: true }
    );

    async function handleSelect(id: string) {
      emit("select", id);
      await push(id);
    }

    function isNavigable(path: string) {
      const { matched } = resolve(path);
      return (
        matched.length > 0 &&
        matched.every((record) => record.name !== "NotFound")
      );
    }

    function renderIcon(icon: Component | undefined) {
      if (!icon) return undefined;

      return <icon />;
    }

    const { t } = useI18n();

    function renderItems(items: MenuItemType[] | undefined) {
      return items?.map((item) => {
        return (
          <Fragment key={item.path}>
            {item.children?.length ? (
              <VMenuItem
                key={item.path}
                id={item.path}
                title={t(item.name, item.name)}
                v-slots={{
                  icon: () => renderIcon(item.icon),
                }}
                onSelect={handleSelect}
                active={openIds.value.includes(item.path)}
                manualExpand={item.manualExpand}
                navigable={isNavigable(item.path)}
              >
                {renderItems(item.children)}
              </VMenuItem>
            ) : (
              <VMenuItem
                key={item.path}
                id={item.path}
                title={t(item.name, item.name)}
                v-slots={{
                  icon: () => renderIcon(item.icon),
                }}
                onSelect={handleSelect}
                active={openIds.value.includes(item.path)}
                manualExpand={item.manualExpand}
              />
            )}
          </Fragment>
        );
      });
    }

    function groupContentId(index: number) {
      return `${menuId}-group-${index}`;
    }

    function groupLabelId(index: number) {
      return `${menuId}-group-label-${index}`;
    }

    function renderGroup(menu: MenuGroupType, index: number) {
      const open = props.collapsed || !isGroupCollapsed(menu.id);
      const items = menu.items?.length ? renderItems(menu.items) : undefined;

      if (!menu.name) {
        return items;
      }

      return (
        <Fragment>
          <VMenuLabel
            id={groupLabelId(index)}
            controls={groupContentId(index)}
            collapsible={Boolean(menu.items?.length)}
            open={open}
            onToggle={() => toggleGroup(menu.id)}
          >
            {t(menu.name, menu.name)}
          </VMenuLabel>
          {items && (
            <li
              class={[
                "menu-group-content",
                { "menu-group-content--collapsed": !open },
              ]}
              role="none"
            >
              <ul
                id={groupContentId(index)}
                role="group"
                aria-labelledby={groupLabelId(index)}
                inert={!open ? true : undefined}
              >
                {items}
              </ul>
            </li>
          )}
        </Fragment>
      );
    }

    return () => (
      // @ts-ignore
      <VMenu
        openIds={openIds.value}
        ariaLabel={props.ariaLabel}
        collapsed={props.collapsed}
      >
        {props.menus?.map((menu: MenuGroupType, index: number) => {
          return <Fragment key={menu.id}>{renderGroup(menu, index)}</Fragment>;
        })}
      </VMenu>
    );
  },
});

export { RoutesMenu };
