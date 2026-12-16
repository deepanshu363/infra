import { applyQuery } from './helpers';
import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { LogsPayload, LogsState } from './types';

export const initialState: LogsState = {
  // Whether is request is in progress
  fetching: false,
  // Whether an error occurred while fetching the log
  error: '',
  // The console log as a string.
  // This is required so that updates can be appended.
  logs: '',
  // The console log as an array of lines (as matched by the query)
  lines: [],
  // The size of the log loaded so far
  size: 0,
  // Whether the build is still in progress
  more: false,
  // Search query to match in the logs
  query: '',
  // The current match being highlighted
  current: 0,
  // The list of line numbers where the query was matched
  matches: [],
  // Scroll data
  scroll: {
    // The current line number of the position for the `AutoScroller`
    offset: 0,
    // Whether the log is scrolled to the bottom.
    // This is used by the `AutoScroller` to keep scrolling the log
    // to the bottom while more logs are being loaded
    // by a build that is in progress.
    bottom: true,
  },
};

export const slice = createSlice({
  name: 'logs',
  initialState,
  reducers: {
    FETCH_LOGS: state => {
      state.fetching = !state.more;
    },
    FETCH_LOGS_FULFILLED: (state, action: PayloadAction<LogsPayload>) => {
      state.fetching = false;
      state.logs += action.payload.logs;
      state.more = action.payload.more;
      state.size = action.payload.size;
      applyQuery(state);
    },
    FETCH_LOGS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    SET_QUERY: (state, action: PayloadAction<string>) => {
      state.query = action.payload;
      applyQuery(state);
    },
    PREV_MATCH: state => {
      if (state.matches.length > 0) {
        state.current--;
      }
      if (state.current < 1) {
        state.current = state.matches.length;
      }
    },
    NEXT_MATCH: state => {
      if (state.matches.length > 0) {
        state.current++;
      }
      if (state.current > state.matches.length) {
        state.current = 1;
      }
    },
    SET_SCROLL_BOTTOM: (state, action: PayloadAction<boolean>) => {
      state.scroll.bottom = action.payload;
    },
    SET_SCROLL_OFFSET: state => {
      state.scroll.offset = state.lines.length;
    },
    RESET_LOGS: () => initialState,
  },
});

export const {
  FETCH_LOGS,
  FETCH_LOGS_FULFILLED,
  FETCH_LOGS_REJECTED,
  SET_QUERY,
  PREV_MATCH,
  NEXT_MATCH,
  SET_SCROLL_BOTTOM,
  SET_SCROLL_OFFSET,
  RESET_LOGS,
} = slice.actions;

export default slice.reducer;
