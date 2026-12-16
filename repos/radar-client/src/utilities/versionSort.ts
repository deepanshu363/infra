/**
 * Coerse a version value to a valid version or return null
 * if the string cannot be coersed to a valid version string
 *
 * @param value The version value to coerce
 * @returns The coerced value
 */
export const coerce = (value: undefined | null | string) => {
  if (value === undefined || value === null || value === '') {
    return null;
  }
  if (value[0].toLowerCase() === 'v') {
    value = value.substring(1);
  }
  const chunks = value.split('.').map(chunk => {
    return parseInt(chunk, 10);
  });
  const valid = chunks.every(chunk => isFinite(chunk) && !isNaN(chunk) && chunk >= 0);
  if (!valid) {
    return null;
  } else {
    return chunks.join('.');
  }
};

/**
 * Compares two coersed version strings
 *
 * @param a The first version string
 * @param b The second version string
 * @returns The result of the comparison
 */
export const compare = (a: string, b: string): number => {
  // If it is not possible to take a number from
  // the start of the version the versions are equal.
  // If the numbers are not equal, return the result
  // of the comparison, otherwise delete the current
  // number and call this function recursively
  // to check the next number
  const left = a.split('.').filter(Boolean);
  const right = b.split('.').filter(Boolean);
  if (left.length === 0 || right.length === 0) {
    return 0;
  } else if (Number(left[0]) < Number(right[0])) {
    return 1;
  } else if (Number(left[0]) > Number(right[0])) {
    return -1;
  } else {
    left.shift();
    right.shift();
    return compare(left.join('.'), right.join('.'));
  }
};

/**
 * Sort an array of objects that contain a version
 *
 * If two nodes look like versions of some sort,
 * they are sorted according to semantic versioning.
 * If not they are sorted alphabetically.
 *
 * @param selector A function to extract the version from each object in the array
 * @returns A function that can be passed directly to `.sort()`
 */
export const versionSort =
  <T>(selector: (object: T) => string) =>
  (a: T, b: T) => {
    // Try to sort by version in DESC order
    let left = coerce(selector(a));
    let right = coerce(selector(b));
    if (left !== null && right !== null) {
      return compare(left, right);
    }
    // Otherwise alphabetically in ASC order
    left = selector(a) ?? '';
    right = selector(b) ?? '';
    return left.localeCompare(right);
  };
