/**
 * Generates a style object that can be used to color
 * a milestone or status string related to a build.
 */
export const valueClassName = (value: string): string => {
  let className = 'text-body';
  if (!value || !value.trim().length) {
    return className;
  }
  value = value.toUpperCase();
  if (value === 'SUCCESS' || /PASS/.test(value)) {
    className = 'text-success';
  } else if (/PROGRESS/.test(value) || /PENDING/.test(value)) {
    className = 'text-warning';
  } else if (/FAIL/.test(value)) {
    className = 'text-danger';
  } else if (value === 'RC' || value.startsWith('RELEASED')) {
    className = 'text-primary';
  }
  return className;
};
