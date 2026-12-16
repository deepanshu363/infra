import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { applyFilter, defaultPaths, parseFilter, sortNodes } from './helpers';
import { NavigationNode, NavigationState, PathsState, PathStatePayload } from './types';
import { TOGGLE_FAVORITE_FULFILLED } from '../product';

export const initialState: NavigationState = {
  // Whether the data is loading
  fetching: false,
  // The navigation tree data
  data: [],
  // Whether display the tree or a message
  // about there not being any. Used when the
  // filter finds nothing
  haveNodes: false,
  // The error that occurred during the HTTP request
  error: '',
  // The width of the navigation menu in pixels
  width: 340,
  // This is set when a node is clicked onto
  // or by SetActivePath on page load
  activePath: '',
  // The filter string
  filter: '',
  // True when there isn't a single valid
  // predicate in the filter string
  filterError: false,
  // Keeps track of which nodes are 'open' and 'hidden'.
  // 'current' indicates which of the objects below it is in use.
  // 'default' is used when no filter is applied.
  // 'filtered' is used when a filter is applied.
  paths: {
    current: 'default',
    default: {},
    filtered: {},
  },
  // Whether the dropdown menu is open
  open: false,
  // Whether to only display the favorite products
  favorites: false,
};

export const slice = createSlice({
  name: 'navigation',
  initialState,
  reducers: {
    FETCH_NAVIGATION: state => {
      state.fetching = true;
      state.error = '';
    },
    FETCH_NAVIGATION_FULFILLED: (state, action: PayloadAction<NavigationNode[]>) => {
      state.fetching = false;
      state.data = sortNodes(action.payload);
      state.haveNodes = !!action.payload.length;
      state.paths.default = defaultPaths(action.payload, state.paths.default);
      state.paths.filtered = applyFilter(action.payload, parseFilter(state.filter));
    },
    FETCH_NAVIGATION_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.data = [];
      state.error = action.payload;
    },
    SET_NAVIGATION_WIDTH: (state, action: PayloadAction<number>) => {
      state.width = action.payload;
    },
    TOGGLE_NAVIGATION: state => {
      state.width = state.width < 4 ? initialState.width : 0;
    },
    SET_ACTIVE_NAVIGATION_PATH: (state, action: PayloadAction<string>) => {
      state.activePath = action.payload;
    },
    SET_NAVIGATION_PATH_STATE: (state, action: PayloadAction<PathStatePayload>) => {
      if (!state.paths[state.paths.current][action.payload.path]) {
        state.paths[state.paths.current][action.payload.path] = {
          open: action.payload.state,
          hidden: false,
        };
      } else {
        state.paths[state.paths.current][action.payload.path].open = action.payload.state;
      }
    },
    COLLAPSE_ALL_NAVIGATION_NODES: state => {
      state.paths[state.paths.current] = Object.entries(state.paths[state.paths.current]).reduce(
        (accumulator, path) => {
          accumulator[path[0]] = {
            ...path[1],
            open: false,
          };
          return accumulator;
        },
        {} as PathsState,
      );
    },
    SET_NAVIGATION_FILTER_TEXT: (state, action: PayloadAction<string>) => {
      state.filter = action.payload;
    },
    FILTER_NAVIGATION_DATA: state => {
      const data = state.favorites ? state.data.filter(a => a.isFavorite) : state.data;
      const parsed = parseFilter(state.filter);
      const filtered = applyFilter(data, parsed);
      state.paths.current = parsed.length ? 'filtered' : 'default';
      state.paths.filtered = filtered;
      state.haveNodes = parsed.length
        ? Object.values(filtered).some(i => !i.hidden)
        : !!data.length;
      state.filterError = !parsed.length && !!state.filter.length;
    },
    TOGGLE_MENU: state => {
      state.open = !state.open;
    },
    TOGGLE_FAVORITES: state => {
      state.favorites = !state.favorites;
    },
    HIDE_MENU: state => {
      state.open = false;
    },
  },
  extraReducers: builder => {
    builder.addCase(TOGGLE_FAVORITE_FULFILLED, (state, action) => {
      state.data = state.data.map(item => {
        if (item.shortName === action.payload.ProductName) {
          item.isFavorite = action.payload.IsFavorite;
        }
        return item;
      });
    });
  },
});

export const {
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
  SET_NAVIGATION_WIDTH,
  TOGGLE_NAVIGATION,
  SET_ACTIVE_NAVIGATION_PATH,
  SET_NAVIGATION_PATH_STATE,
  COLLAPSE_ALL_NAVIGATION_NODES,
  SET_NAVIGATION_FILTER_TEXT,
  FILTER_NAVIGATION_DATA,
  TOGGLE_MENU,
  TOGGLE_FAVORITES,
  HIDE_MENU,
} = slice.actions;

export default slice.reducer;
