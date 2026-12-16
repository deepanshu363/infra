/**
 * This helper can be used to create a comparator that can be passed
 * to `useSelector()`, when the return value is an array and you would
 * like to avoid unnecessary re-renders, since `shallowEqual` will
 * always return `false` on every change to the relevant redux slice.
 *
 * This method should be used when the objects in the array have a unique field.
 *
 * For example:
 * ```
 * type Product = { ProductId: number };
 * const comparator = arrayEqualByProp('ProductId');
 * const products : Product[] = useSelector(state => state.products, comparator);
 * ```
 *
 * @param prop The name of the unique property in the array of objects.
 * @returns A new comparator
 */
export const arrayEqualByProp =
  <T>(prop: keyof T) =>
  (a: T[], b: T[]) =>
    a.length === b.length && a.every((_, i) => a[i][prop] === b[i][prop]);

/**
 * This helper can be used to create a comparator that can be passed
 * to `useSelector()`, when the return value is an array and you would
 * like to avoid unnecessary re-renders, since `shallowEqual` will
 * always return `false` on every change to the relevant redux slice.
 *
 * This method should be used when the objects in the array don't have
 * a unique field, and several fields must be used to uniquely identify
 * the individual objects.
 *
 * For example:
 * ```
 * type Person = { Name: string; Surname: string; };
 * const comparator = arrayEqualByFunc(['Name', 'Surname']);
 * const people : Person[] = useSelector(state => state.people, comparator);
 * ```
 *
 * @param props An array of names of properties in the array of objects.
 * @returns A new comparator
 */
export const arrayEqualByProps =
  <T>(props: (keyof T)[]) =>
  (a: T[], b: T[]) =>
    a.length === b.length && a.every((_, i) => props.every(prop => a[i][prop] === b[i][prop]));

/**
 * This helper can be used to create a comparator that can be passed
 * to `useSelector()`, when the return value is an array and you would
 * like to avoid unnecessary re-renders, since `shallowEqual` will
 * always return `false` on every change to the relevant redux slice.
 *
 * This method should be used when the objects in the array don't have
 * a unique field, and several deeply nested fields must be used
 * to uniquely identify the individual objects.
 *
 * For example:
 * ```
 * type Person = { Name: string; Surname: string; };
 * const comparator = arrayEqualByFunc(person => person.Name + person.Surname);
 * const people : Person[] = useSelector(state => state.people, comparator);
 * ```
 *
 * @param func The function thatuniquely identifies an object
 * @returns A new comparator
 */
export const arrayEqualByFunc =
  <T>(func: (t: T) => string) =>
  (a: T[], b: T[]) =>
    a.length === b.length && a.every((_, i) => func(a[i]) === func(b[i]));
