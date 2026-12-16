import { Column, Location } from '../redux/slices/builds/types';

/**
 * Used in the builds table to dynamically hide
 * the component version column
 * if a version has been selected
 *
 * @param location The currect location
 * @returns Function that takes a column and returns `true` or `false`
 */
export const filterColumn = (location: Location | undefined) => (column: Column) => {
  if (location?.version) {
    return column.Name !== 'ComponentVersion';
  }
  return true;
};
