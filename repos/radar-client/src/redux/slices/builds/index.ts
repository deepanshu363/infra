import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Item } from 'split-page-numbers';
import { addShortColumnNames } from './helpers';
import { BuildsResponse, BuildsState, Location } from './types';

export const initialState: BuildsState = {
  columns: [],
  count: 0,
  fetching: false,
  error: '',
  sortColumn: '',
  sortAscending: false,
  pager: {
    number: 0,
    size: 15,
  },
  filter: '',
};

export const slice = createSlice({
  name: 'builds',
  initialState,
  reducers: {
    FETCH_BUILDS: (state, action: PayloadAction<Location | undefined>) => {
      state.fetching = true;
      state.error = '';
      // The first time FETCH_BUILDS is dispatched
      // with location data, when loading the table.
      // Any subsequent dispatch of FETCH_BUILDS
      // is an effect of either the filter,
      // sorting or pagination change.
      // No need to change state, this reload will
      // be handled in the updateBuilds epic.
      if (action.payload) {
        state.pager.number = 0;
        state.pager.focus = undefined;
        state.location = action.payload;
      }
    },
    FETCH_BUILDS_FULFILLED: (state, action: PayloadAction<BuildsResponse>) => {
      state.fetching = false;
      state.builds = action.payload.Builds;
      state.columns = addShortColumnNames(action.payload.Columns);
      state.count = action.payload.Count;
      state.sortColumn =
        state.sortColumn || action.payload.Columns?.find(c => c.DefaultSortColumn)?.Name;
    },
    FETCH_BUILDS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    CANCEL_FETCH_BUILDS: () => {},
    BUILDS_TABLE_SET_PAGE_NUMBER: (state, action: PayloadAction<number>) => {
      state.pager.number = action.payload;
      state.pager.focus = undefined;
    },
    BUILDS_TABLE_SET_PAGE_FOCUS: (state, action: PayloadAction<Item | undefined>) => {
      state.pager.focus = action.payload;
    },
    BUILDS_TABLE_SET_PAGE_SIZE: (state, action: PayloadAction<number>) => {
      state.pager.number = 0;
      state.pager.focus = undefined;
      state.pager.size = action.payload;
    },
    BUILDS_TABLE_SET_SORT_COLUMN: (state, action: PayloadAction<string>) => {
      state.pager.number = 0;
      state.pager.focus = undefined;
      if (state.sortColumn === action.payload) {
        state.sortAscending = !state.sortAscending;
      } else {
        state.sortColumn = action.payload;
      }
    },
    BUILDS_TABLE_SET_FILTER: (state, action: PayloadAction<string>) => {
      state.filter = action.payload;
      state.pager.number = 0;
      state.pager.focus = undefined;
    },
    BUILDS_TABLE_RESET: state => ({
      ...initialState,
      columns: state.columns,
      sortColumn: state.sortColumn,
      sortAscending: state.sortAscending,
      pager: {
        ...initialState.pager,
        size: state.pager.size,
      },
      filter: state.filter,
    }),
  },
});

export const {
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
  CANCEL_FETCH_BUILDS,
  BUILDS_TABLE_SET_PAGE_NUMBER,
  BUILDS_TABLE_SET_PAGE_FOCUS,
  BUILDS_TABLE_SET_PAGE_SIZE,
  BUILDS_TABLE_SET_SORT_COLUMN,
  BUILDS_TABLE_SET_FILTER,
  BUILDS_TABLE_RESET,
} = slice.actions;

export default slice.reducer;
