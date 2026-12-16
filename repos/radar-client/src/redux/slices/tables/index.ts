import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Item } from 'split-page-numbers';
import { TableState, WithId } from './types';

/**
 * The initial state for the tables is an empty array.
 * As new tables get registered via the `INIT` action,
 * their states are added to this array.
 */
export const initialState: TableState[] = [];

/**
 * A helper function that applies a callback function to the state of
 * the table that matches the `id` in the payload.
 *
 * @param state The entire state for all tables
 * @param action The action to handle
 * @param callback The callback function to execute on the relevant table state
 * @returns The transformed state
 */
const setTableValue = (
  state: TableState[],
  action: PayloadAction<WithId<any>>,
  callback: (table: TableState) => void,
) =>
  state.forEach(t => {
    if (t.id === action.payload.id) {
      callback(t);
    }
    return t;
  });

export const slice = createSlice({
  name: 'tables',
  initialState,
  reducers: {
    INIT: (state, action: PayloadAction<WithId<string>>) => {
      if (!state.find(t => t.id === action.payload.id)) {
        state.push({
          id: action.payload.id,
          sortColumn: action.payload.payload,
          sortAscending: true,
          filter: '',
          pager: {
            size: 10,
            number: 0,
          },
        });
      }
    },
    SET_SORT_ORDER: (state, action: PayloadAction<WithId<string>>) =>
      setTableValue(state, action, t => {
        if (t.sortColumn === action.payload.payload) {
          t.sortAscending = !t.sortAscending;
        } else {
          t.sortColumn = action.payload.payload;
          t.sortAscending = true;
        }
      }),
    SET_PAGE_SIZE: (state, action: PayloadAction<WithId<number>>) =>
      setTableValue(state, action, t => {
        t.pager.size = action.payload.payload;
        t.pager.number = 0;
        t.pager.focus = undefined;
      }),
    SET_PAGE_NUMBER: (state, action: PayloadAction<WithId<number>>) =>
      setTableValue(state, action, t => {
        t.pager.number = action.payload.payload;
        t.pager.focus = undefined;
      }),
    SET_PAGE_FOCUS: (state, action: PayloadAction<WithId<Item | undefined>>) =>
      setTableValue(state, action, t => (t.pager.focus = action.payload.payload)),
    SET_FILTER: (state, action: PayloadAction<WithId<string>>) =>
      setTableValue(state, action, t => {
        t.filter = action.payload.payload;
        t.pager.number = 0;
        t.pager.focus = undefined;
      }),
  },
});

export const { INIT, SET_SORT_ORDER, SET_PAGE_SIZE, SET_PAGE_NUMBER, SET_PAGE_FOCUS, SET_FILTER } =
  slice.actions;

export default slice.reducer;
