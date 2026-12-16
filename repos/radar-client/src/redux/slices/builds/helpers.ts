import { BuildsSearchCriteria, Column } from './types';

/**
 * Adds a ShortName property to each item in an array of column objects.
 * These properties can then be used when filtering the builds by a column
 *
 * @param columns The array of columns to which to add the short names
 * @returns The new array of columns
 */
export const addShortColumnNames = (columns: Column[]) => {
  const alphabet = 'abcdefghijklmnopqrstuvwxyz'.split('');
  return columns.reduce((accumulator, value) => {
    // take all the available characters from the long column name
    const chars = value.Name.toLowerCase().split('');
    // for long column names that are only a few characters in length,
    // by the time we get to them, it is possible that all their
    // characters already be used, so let's append the rest of the alphabet
    // to the array of available characters and call that our list of choices
    const choices = [...chars, ...alphabet.filter(letter => chars.indexOf(letter) === -1)];
    // grab all the characters that have already been used up to this point
    const used = accumulator.map(s => s.ShortName);
    // add our modified column object to the accumulator
    accumulator.push({
      ...value,
      // the first unused character from the list of choices will be the short column name
      ShortName: choices.find(choice => used.indexOf(choice) === -1),
    });
    return accumulator;
  }, [] as Column[]);
};

/**
 * Parses a filter string into an array of objects that
 * can be passed to the backend API, so that it can perform
 * the requested search.
 *
 * @param filter The filter string
 * @param columns The definitions of all available columns
 * @returns The filter parsed into an array
 */
export const parseFilter = (filter: string, columns: Column[]): BuildsSearchCriteria[] => {
  if (!filter) {
    return [];
  }
  const criteria = filter
    .split(' ')
    .filter(word => word.length) // remove empty strings
    .map(word => {
      if (word.indexOf(':') > -1) {
        // a word that contains a semicolon is a search by column
        const split = word.split(':');
        // iterate over every column definition
        // check if the short name of any of them
        // match the first half of the split word
        // if none of them do just leave the first
        // half of the split word
        let column = columns.reduce((current, next) => {
          if (next.ShortName === current) {
            return next.Name;
          }
          return current;
        }, split.shift());
        return {
          Column: column,
          Criteria: split.join(':'),
        };
      } else {
        // no semicolon means search every column
        return {
          Column: undefined,
          Criteria: word,
        };
      }
    });
  return criteria;
};
