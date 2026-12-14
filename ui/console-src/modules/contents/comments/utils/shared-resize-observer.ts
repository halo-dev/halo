type ResizeCallback = () => void;

const callbacks = new Map<Element, ResizeCallback>();
let observer: ResizeObserver | undefined;

export function observeResize(element: Element, callback: ResizeCallback) {
  if (!observer) {
    observer = new ResizeObserver((entries) => {
      for (const entry of entries) {
        callbacks.get(entry.target)?.();
      }
    });
  }

  callbacks.set(element, callback);
  observer.observe(element);
}

export function unobserveResize(element: Element) {
  callbacks.delete(element);
  observer?.unobserve(element);

  if (callbacks.size === 0) {
    observer?.disconnect();
    observer = undefined;
  }
}
