/**
 * An ordered list of available VM sizes.
 * If you are adding another one, make sure that the list is ordered
 * in ascending order from smallest value to the largest one.
 */
export const VM_SIZES = ['small', 'medium', 'large'] as const;

/**
 * Bootstrap styles for the server sizes
 */
export const VM_SIZE_STYLES = {
  small: 'success',
  medium: 'warning',
  large: 'danger',
} as const;
