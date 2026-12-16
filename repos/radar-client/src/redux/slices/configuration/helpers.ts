import { ConfigurationGroup, ConfigurationValue } from './types';

/**
 * Converts `ConfigurationValue` object from the form
 * used to submit the changes to the backend
 * to a new object that is committed to the state.
 *
 * @param value The `ConfigurationValue` to convert
 * @returns The new `ConfigurationValue` object
 */
export const createValue = (value: ConfigurationValue): ConfigurationValue => ({
  ...value,
  Key: value.NewKey ?? '',
});

/**
 * Converts `ConfigurationGroup` object from the form
 * used to submit the changes to the backend
 * to a new object that is committed to the state.
 *
 * @param group The `ConfigurationGroup` to convert
 * @returns The new `ConfigurationGroup` object
 */
export const createGroup = (group: ConfigurationGroup): ConfigurationGroup => ({
  ...group,
  Name: group.NewName ?? '',
});
