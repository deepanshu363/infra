import { Script } from './types';

/**
 * Initialises all the parameters for a script to empty strings
 *
 * @param scripts The list of available scripts
 * @param name The name of the selected script
 * @returns An object with empty parameter values
 */
export const initParameters = (scripts: Script[], name: string) =>
  scripts
    .find(s => s.Name === name)!
    .Parameters.reduce(
      (prev, next) => {
        prev[next] = '';
        return prev;
      },
      {} as { [key: string]: string },
    );
