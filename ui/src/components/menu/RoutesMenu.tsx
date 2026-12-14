import { VMenu, VMenuItem, VMenuLabel } from "@halo-dev/components";
import type { MenuGroupType, MenuItemType } from "@halo-dev/ui-shared";
import type { Component, PropType } from "vue";
import { Fragment, computed, defineComponent } from "vue";
import { useI18n } from "vue-i18n";
import type { RouteLocationMatched } from "vue-router";
import { useRoute, useRouter } from "vue-router";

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
    const { push } = useRouter();

    const openIds = computed(() => {
      return route.matched.map((item: RouteLocationMatched) => item.path);
    });

    async function handleSelect(id: string) {
      emit("select", id);
      await push(id);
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

    return () => (
      // @ts-ignore
      <VMenu
        openIds={openIds.value}
        ariaLabel={props.ariaLabel}
        collapsed={props.collapsed}
      >
        {props.menus?.map((menu: MenuGroupType) => {
          return (
            <Fragment key={menu.id}>
              {menu.name && <VMenuLabel>{t(menu.name, menu.name)}</VMenuLabel>}
              {menu.items?.length && renderItems(menu.items)}
            </Fragment>
          );
        })}
      </VMenu>
    );
  },
});

export { RoutesMenu };
