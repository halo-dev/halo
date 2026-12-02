const textClassification = {
  label: "block text-sm font-medium text-gray-700 formkit-invalid:text-red-500",
  wrapper: "flex flex-col gap-1.5",
  inner:
    "bg-white inline-flex items-center w-full relative box-border border border-gray-300 formkit-invalid:border-red-500 h-9 rounded-base overflow-hidden focus-within:border-primary focus-within:shadow-xs sm:max-w-lg transition-all",
  input: "resize-none w-full py-0 text-black block transition-all px-3 text-sm",
};

const boxClassification = {
  label: textClassification.label,
  legend: `${textClassification.label} px-2`,
  fieldset:
    "group border border-gray-300 rounded-base px-2 py-2 focus-within:border-primary max-w-lg",
  wrapper: "flex items-center cursor-pointer group-[.formkit-fieldset]:px-2",
  input: "form-check-input mr-2",
  inner: "flex items-center",
};

const buttonClassification = {
  wrapper: "mb-1",
  input:
    "bg-blue-500 hover:bg-blue-700 text-white text-sm font-normal py-3 px-5 rounded",
};

const selectClassification = {
  label: textClassification.label,
  wrapper: textClassification.wrapper,
  inner:
    "group/select min-h-[36px] inline-flex items-center w-full relative box-border border border-gray-300 formkit-invalid:border-red-500 rounded-base overflow-hidden focus-within:border-primary focus-within:shadow-xs sm:max-w-lg transition-all",
  input: "py-0",
};

const theme: Record<string, Record<string, string>> = {
  global: {
    form: "formkit-stack divide-y divide-gray-100",
    outer:
      "formkit-disabled:opacity-70 formkit-disabled:cursor-not-allowed formkit-disabled:pointer-events-none min-w-0 transition-all",
    help: "text-xs mt-1 text-gray-500",
    messages:
      "formkit-messages list-none p-0 mt-1.5 mb-0 space-y-1 transition-all",
    message: "text-red-500 text-xs",
    verificationForm: "formkit-stack pt-4 divide-y divide-gray-100",
  },
  button: buttonClassification,
  color: {
    ...textClassification,
    inner: "inline-flex items-center gap-1",
    input:
      "w-16 h-8 appearance-none cursor-pointer border border-gray-300 rounded-md p-1",
  },
  iconify: {
    ...textClassification,
    inner: "inline-flex items-center gap-1",
  },
  file: {
    ...textClassification,
    input: "resize-none w-full text-black block transition-all px-3 text-sm",
    noFiles: "block text-gray-800 text-sm mb-1",
    fileItem: "block flex text-gray-800 text-sm mb-1",
    fileRemove: "ml-auto text-blue-500 text-sm",
  },
  checkbox: {
    ...boxClassification,
    fieldset: `${boxClassification.fieldset} formkit-checkbox-fieldset`,
    help: "group-[.formkit-checkbox-fieldset]:px-2",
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
      "form-range appearance-none w-full h-2 p-0 bg-gray-200 rounded-full focus:outline-hidden focus:ring-0 focus:shadow-none",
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
      "flex h-full w-full items-center justify-between px-3 py-0 text-sm text-black transition-all",
  },
  datetimepicker: {
    ...textClassification,
    input:
      "flex h-full w-full items-center justify-between px-3 py-0 text-sm text-black transition-all",
  },
  textarea: {
    ...textClassification,
    inner: textClassification.inner.replace("h-9", "h-full"),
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
    item: "border rounded-base grid grid-cols-12 focus-within:border-primary transition-all overflow-visible focus-within:shadow-xs",
    content: "formkit-stack flex-1 p-2 col-span-11 divide-y divide-gray-100",
    controls:
      "flex flex-col items-center justify-center gap-1.5 py-2 bg-gray-200 col-span-1 flex items-center justify-center",
    control:
      "cursor-pointer text-gray-500 transition-all hover:text-primary disabled:!cursor-not-allowed disabled:opacity-50 disabled:hover:!text-gray-500",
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
    item: "grid grid-cols-12 focus-within:border-primary transition-all gap-1.5 overflow-visible",
    content: "formkit-stack flex-1 col-span-9 divide-y divide-gray-100",
    controls: "flex items-center justify-center gap-1 col-span-3",
    control:
      "cursor-pointer text-gray-500 transition-all hover:text-primary disabled:!cursor-not-allowed disabled:opacity-50 disabled:hover:!text-gray-500",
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
    inner: "formkit-stack flex flex-col px-2 divide-y divide-gray-100",
  },
  tagSelect: {
    ...textClassification,
    inner: `${textClassification.inner} !overflow-visible !h-auto min-h-[2.25rem]`,
    input: `w-0 flex-grow bg-transparent py-1 px-3 block transition-all text-sm`,
    "post-tags-wrapper": "flex min-h-7 w-full items-center",
    "post-tags": "flex w-full flex-wrap items-center",
    "post-tag-wrapper": "inline-flex items-center p-1",
    "post-tags-button": "inline-flex h-full cursor-pointer items-center px-1",
    "dropdown-wrapper": "max-h-96 w-full overflow-auto bg-white",
  },
  categorySelect: {
    ...textClassification,
    inner: `${textClassification.inner} !overflow-visible !h-auto min-h-[2.25rem]`,
    input: `w-0 flex-grow bg-transparent py-1 px-3 block transition-all text-sm`,
    "post-categories-wrapper": "flex min-h-7 w-full items-center",
    "post-categories": "flex w-full flex-wrap items-center",
    "post-categories-button":
      "inline-flex h-full cursor-pointer items-center px-1",
    "dropdown-wrapper": "max-h-96 w-full overflow-auto bg-white",
  },
  secret: {
    inner: "w-full sm:max-w-lg",
    wrapper: textClassification.wrapper,
    label: textClassification.label,
  },
};

export default theme;
