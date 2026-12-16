/**
 * Check if a `string` is a key in `T`
 * @param key The key to check
 * @param obj The object whose `Type` to check
 * @returns `true` if `key` exists in `T`
 */
export function isObjKey<T extends object>(key: PropertyKey, obj: T): key is keyof T {
  return key in obj;
}
