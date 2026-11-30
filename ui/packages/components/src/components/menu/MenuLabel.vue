<template>
  <li class="menu-label flex flex-col">
    <slot />
  </li>
</template>
<style>
@reference "../../styles/tailwind.css";

.menu-label {
  @apply px-2 py-2.5 text-sm font-normal text-gray-500;
}
</style>
