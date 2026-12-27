const textClassification = {
  label:
    "block text-sm font-medium text-foreground-secondary formkit-invalid:text-danger",
  wrapper: "flex flex-col gap-1.5",
  inner:
    "bg-surface inline-flex items-center w-full relative box-border border border-input formkit-invalid:border-danger formkit-invalid:ring-danger/30 h-[var(--ui-control-height-md)] rounded-base overflow-hidden focus-within:border-ring focus-within:ring-2 focus-within:ring-ring/30 sm:max-w-lg transition-all",
  input:
    "resize-none w-full border-none bg-transparent py-0 text-foreground block transition-all px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] placeholder:text-foreground-muted",
};

const boxClassification = {
  label: textClassification.label,
  legend: `${textClassification.label} px-2`,
  fieldset:
    "group border border-input rounded-base px-2 py-2 focus-within:border-ring max-w-lg",
  wrapper: "flex items-center cursor-pointer group-[.formkit-fieldset]:px-2",
  input: "form-check-input mr-2 text-primary",
  inner: "flex items-center",
};

const buttonClassification = {
  wrapper: "mb-1",
  input:
    "bg-primary hover:bg-primary-hover text-primary-foreground text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] font-medium h-[var(--ui-control-height-md)] px-[var(--ui-control-padding-x-md)] rounded-base",
};

const selectClassification = {
  label: textClassification.label,
  wrapper: textClassification.wrapper,
  inner:
    "group/select bg-surface min-h-[var(--ui-control-height-md)] inline-flex items-center w-full relative box-border border border-input formkit-invalid:border-danger formkit-invalid:ring-danger/30 rounded-base overflow-hidden focus-within:border-ring focus-within:ring-2 focus-within:ring-ring/30 sm:max-w-lg transition-all",
  input: "py-0",
};

const theme: Record<string, Record<string, string>> = {
  global: {
    form: "formkit-stack divide-y divide-border",
    outer:
      "formkit-disabled:opacity-disabled formkit-disabled:cursor-not-allowed formkit-disabled:pointer-events-none min-w-0 transition-all",
    help: "text-xs mt-1 text-foreground-muted",
    messages:
      "formkit-messages list-none p-0 mt-1.5 mb-0 space-y-1 transition-all",
    message: "text-danger text-xs",
    verificationForm: "formkit-stack pt-4 divide-y divide-border",
  },
  button: buttonClassification,
  color: {
    ...textClassification,
    inner: "inline-flex items-center gap-1",
    input:
      "w-16 h-control-md appearance-none cursor-pointer border border-input rounded-md p-1",
  },
  iconify: {
    ...textClassification,
    inner: "inline-flex items-center gap-1",
  },
  file: {
    ...textClassification,
    input:
      "resize-none w-full text-foreground block transition-all px-[var(--ui-control-padding-x-md)] text-[length:var(--ui-control-font-size-md)]",
    noFiles: "block text-foreground text-sm mb-1",
    fileItem: "block flex text-foreground text-sm mb-1",
    fileRemove: "ml-auto text-link text-sm",
  },
  checkbox: {
    ...boxClassification,
    fieldset: `${boxClassification.fieldset} formkit-checkbox-fieldset`,
    help: "group-[.formkit-checkbox-fieldset]:px-2 group-[.formkit-checkbox-fieldset]:mb-2",
    options: "px-2",
    wrapper: "flex items-center cursor-pointer",
  },
  switch: {
    ...boxClassification,
    wrapper: "flex items-center gap-2 cursor-pointer",
  },
  radio: {
    ...boxClassification,
    input: boxClassification.input.replace("rounded-xs", "rounded-full"),
    help: "px-2 mb-2",
  },
  range: {
    ...textClassification,
    inner: "w-full sm:max-w-lg",
    input:
      "form-range appearance-none w-full h-2 p-0 bg-surface-muted rounded-full focus:outline-hidden focus:ring-0 focus:shadow-none",
  },
  search: textClassification,
  select: selectClassification,
  nativeSelect: textClassification,
  submit: buttonClassification,
  tel: textClassification,
  text: textClassification,
  time: textClassification,
  url: textClassification,
  week: textClassification,
  month: textClassification,
  number: textClassification,
  password: textClassification,
  email: textClassification,
  date: textClassification,
  "datetime-local": textClassification,
  datepicker: {
    ...textClassification,
    input:
      "flex h-full w-full items-center justify-between px-[var(--ui-control-padding-x-md)] py-0 text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] text-foreground transition-all",
  },
  datetimepicker: {
    ...textClassification,
    input:
      "flex h-full w-full items-center justify-between px-[var(--ui-control-padding-x-md)] py-0 text-[length:var(--ui-control-font-size-md)] leading-[var(--ui-control-line-height-md)] text-foreground transition-all",
  },
  textarea: {
    ...textClassification,
    inner: textClassification.inner.replace(
      "h-[var(--ui-control-height-md)]",
      "h-full"
    ),
    input: textClassification.input
      .replace("resize-none", "resize-y")
      .replace("py-0", "py-2"),
  },
  repeater: {
    label: textClassification.label,
    legend: `${textClassification.label} px-2`,
    fieldset: boxClassification.fieldset,
    wrapper: boxClassification.wrapper,
    help: "px-2 mb-2",
    inner: "flex flex-col gap-4",
    items: "flex flex-col w-full gap-2 rounded-base",
    item: "border border-border rounded-base grid grid-cols-12 focus-within:border-ring transition-all overflow-visible focus-within:shadow-xs",
    content: "formkit-stack flex-1 p-2 col-span-11 divide-y divide-border",
    controls:
      "flex flex-col items-center justify-center gap-1.5 py-2 bg-surface-muted col-span-1 flex items-center justify-center",
    control:
      "cursor-pointer text-foreground-muted transition-all hover:text-primary-strong disabled:!cursor-not-allowed disabled:opacity-disabled disabled:hover:!text-foreground-muted",
  },
  array: {
    label: textClassification.label,
    wrapper: "flex flex-col gap-0",
  },
  toggle: {
    label: textClassification.label,
    wrapper: textClassification.wrapper,
    inner: "inline-flex items-center gap-1",
  },
  attachment: {
    label: textClassification.label,
    inner: "inline-flex w-full",
    wrapper: "flex flex-col gap-1.5 w-full",
  },
  list: {
    label: textClassification.label,
    legend: `${textClassification.label} px-2`,
    fieldset: boxClassification.fieldset,
    wrapper: boxClassification.wrapper,
    help: "px-2 mb-2",
    inner: "flex flex-col gap-4 px-2",
    items: "flex flex-col w-full gap-2 rounded-base",
    item: "grid grid-cols-12 focus-within:border-ring transition-all gap-1.5 overflow-visible",
    content: "formkit-stack flex-1 col-span-9 divide-y divide-border",
    controls: "flex items-center justify-center gap-1 col-span-3",
    control:
      "cursor-pointer text-foreground-muted transition-all hover:text-primary-strong disabled:!cursor-not-allowed disabled:opacity-disabled disabled:hover:!text-foreground-muted",
    up: "flex",
    remove: "flex",
    insert: "flex",
    down: "flex",
  },
  group: {
    label: textClassification.label,
    legend: `${textClassification.label} px-2`,
    fieldset: boxClassification.fieldset,
    wrapper: boxClassification.wrapper,
    help: "px-2 mb-2",
    inner: "formkit-stack flex flex-col px-2 divide-y divide-border",
  },
  tagSelect: {
    ...textClassification,
    inner: `${textClassification.inner} !overflow-visible !h-auto min-h-[var(--ui-control-height-md)]`,
    input: `w-0 flex-grow bg-transparent py-1 px-[var(--ui-control-padding-x-md)] block transition-all text-[length:var(--ui-control-font-size-md)]`,
    "post-tags-wrapper": "flex min-h-control-sm w-full items-center",
    "post-tags": "flex w-full flex-wrap items-center",
    "post-tag-wrapper": "inline-flex items-center p-1",
    "post-tags-button": "inline-flex h-full cursor-pointer items-center px-1",
    "dropdown-wrapper": "w-full bg-surface",
    "dropdown-viewport": "max-h-96",
  },
  categorySelect: {
    ...textClassification,
    inner: `${textClassification.inner} !overflow-visible !h-auto min-h-[var(--ui-control-height-md)]`,
    input: `w-0 flex-grow bg-transparent py-1 px-[var(--ui-control-padding-x-md)] block transition-all text-[length:var(--ui-control-font-size-md)]`,
    "post-categories-wrapper": "flex min-h-control-sm w-full items-center",
    "post-categories": "flex w-full flex-wrap items-center",
    "post-categories-button":
      "inline-flex h-full cursor-pointer items-center px-1",
    "dropdown-wrapper": "w-full bg-surface",
    "dropdown-viewport": "max-h-96",
  },
  secret: {
    inner: "w-full sm:max-w-lg",
    wrapper: textClassification.wrapper,
    label: textClassification.label,
  },
};

export default theme;
