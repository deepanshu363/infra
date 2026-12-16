import { Line, LogsState } from './types';

/**
 * Updates the state after more logs are loaded or the query is updated.
 * The console log string is split into lines and each line is split
 * into parts and each part is marked as a match to the query or not.
 * The list of matches is the collection of line numbers where
 * the query is matched.
 *
 * @param state The state to update
 */
export const applyQuery = (state: LogsState) => {
  const query = state.query.toLowerCase();
  const split = state.logs.trim().split(/\r?\n/);
  if (split[split.length - 1] === '') {
    split.pop();
  }
  const matches: number[] = [];
  state.lines = split.map((line, index) => {
    const parsed: Line[] = [];
    let previous = 0;
    if (query) {
      const lowered = line.toLowerCase();
      let current = lowered.indexOf(query);
      while (current !== -1) {
        if (previous !== current) {
          parsed.push({
            value: line.substring(previous, current),
            match: false,
          });
        }
        parsed.push({
          value: line.substring(current, current + query.length),
          match: true,
        });
        if (matches.indexOf(index) === -1) {
          matches.push(index);
        }
        previous = current + query.length;
        current = lowered.indexOf(query, current + query.length + 1);
      }
    }
    parsed.push({
      value: line.substring(previous, line.length),
      match: false,
    });
    return parsed;
  });
  state.matches = matches;
  if (matches.length > 0) {
    state.current = 1;
  } else {
    state.current = 0;
  }
};
