import { MockedFunction, describe, expect, it, vi } from 'vitest';
import reducer, {
  COLLAPSE_ALL_NAVIGATION_NODES,
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
  FILTER_NAVIGATION_DATA,
  HIDE_MENU,
  initialState,
  SET_ACTIVE_NAVIGATION_PATH,
  SET_NAVIGATION_FILTER_TEXT,
  SET_NAVIGATION_PATH_STATE,
  SET_NAVIGATION_WIDTH,
  TOGGLE_FAVORITES,
  TOGGLE_MENU,
  TOGGLE_NAVIGATION,
} from '.';
import { applyFilter, parseFilter, sortNodes, defaultPaths } from './helpers';
import { TOGGLE_FAVORITE_FULFILLED } from '../product';

const applyFilterMock = applyFilter as MockedFunction<typeof applyFilter>;
applyFilterMock.mockImplementation(() => ({ APPLIED: { open: true, hidden: false } }));
const parseFilterMock = parseFilter as MockedFunction<typeof parseFilter>;
parseFilterMock.mockImplementation(() => [['FILTERED']]);
const defaultPathsMock = defaultPaths as MockedFunction<typeof defaultPaths>;
defaultPathsMock.mockImplementation(() => ({ DEFAULT: { open: false, hidden: true } }));
const sortNodesMock = sortNodes as MockedFunction<typeof sortNodes>;
sortNodesMock.mockImplementation(() => [
  { shortName: 'SORTED', longName: 'SORTED', isFavorite: false },
]);

vi.mock('./helpers', () => ({
  sortNodes: vi.fn(),
  defaultPaths: vi.fn(),
  parseFilter: vi.fn(),
  applyFilter: vi.fn(),
}));

const mockData = [{ shortName: 'FOO', longName: 'BAR', isFavorite: false }];

describe('builds reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_NAVIGATION', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_NAVIGATION(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
    });
  });

  it('FETCH_NAVIGATION_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          filter: 'DUMMY_FILTER',
        },
        FETCH_NAVIGATION_FULFILLED(mockData),
      ),
    ).toEqual({
      ...initialState,
      data: [{ longName: 'SORTED', shortName: 'SORTED', isFavorite: false }],
      filter: 'DUMMY_FILTER',
      haveNodes: true,
      paths: {
        ...initialState.paths,
        default: { DEFAULT: { open: false, hidden: true } },
        filtered: { APPLIED: { open: true, hidden: false } },
      },
    });
  });

  it('FETCH_NAVIGATION_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
        },
        FETCH_NAVIGATION_REJECTED('OOPS!'),
      ),
    ).toEqual({
      ...initialState,
      error: 'OOPS!',
    });
  });

  it('SET_NAVIGATION_WIDTH', () => {
    expect(reducer(initialState, SET_NAVIGATION_WIDTH(555))).toEqual({
      ...initialState,
      width: 555,
    });
  });

  it('TOGGLE_NAVIGATION', () => {
    expect(reducer(initialState, TOGGLE_NAVIGATION())).toEqual({
      ...initialState,
      width: 0,
    });
    expect(
      reducer(
        {
          ...initialState,
          width: 4,
        },
        TOGGLE_NAVIGATION(),
      ),
    ).toEqual({
      ...initialState,
      width: 0,
    });
    expect(
      reducer(
        {
          ...initialState,
          width: 3,
        },
        TOGGLE_NAVIGATION(),
      ),
    ).toEqual({
      ...initialState,
      width: 340,
    });
  });

  it('SET_ACTIVE_NAVIGATION_PATH', () => {
    expect(reducer(initialState, SET_ACTIVE_NAVIGATION_PATH('DUMMY'))).toEqual({
      ...initialState,
      activePath: 'DUMMY',
    });
  });

  describe('SET_NAVIGATION_PATH_STATE', () => {
    it('should set state for default paths', () => {
      expect(
        reducer(
          {
            ...initialState,
            paths: {
              ...initialState.paths,
              default: {
                DUMMY: {
                  open: false,
                  hidden: false,
                },
                other: {
                  open: false,
                  hidden: false,
                },
              },
            },
          },
          SET_NAVIGATION_PATH_STATE({ path: 'DUMMY', state: true }),
        ),
      ).toEqual({
        ...initialState,
        paths: {
          ...initialState.paths,
          default: {
            DUMMY: {
              open: true,
              hidden: false,
            },
            other: {
              open: false,
              hidden: false,
            },
          },
        },
      });
    });
    it('should set state for filtered paths', () => {
      expect(
        reducer(
          {
            ...initialState,
            paths: {
              ...initialState.paths,
              current: 'filtered',
              filtered: {
                DUMMY: {
                  open: false,
                  hidden: false,
                },
                other: {
                  open: false,
                  hidden: false,
                },
              },
            },
          },
          SET_NAVIGATION_PATH_STATE({ path: 'DUMMY', state: true }),
        ),
      ).toEqual({
        ...initialState,
        paths: {
          ...initialState.paths,
          current: 'filtered',
          filtered: {
            DUMMY: {
              open: true,
              hidden: false,
            },
            other: {
              open: false,
              hidden: false,
            },
          },
        },
      });
    });
    it('should set state for new path', () => {
      expect(
        reducer(
          {
            ...initialState,
            paths: {
              ...initialState.paths,
              current: 'filtered',
              filtered: {
                DUMMY: {
                  open: false,
                  hidden: false,
                },
                other: {
                  open: false,
                  hidden: false,
                },
              },
            },
          },
          SET_NAVIGATION_PATH_STATE({ path: 'NEW', state: true }),
        ),
      ).toEqual({
        ...initialState,
        paths: {
          ...initialState.paths,
          current: 'filtered',
          filtered: {
            DUMMY: {
              open: false,
              hidden: false,
            },
            other: {
              open: false,
              hidden: false,
            },
            NEW: {
              open: true,
              hidden: false,
            },
          },
        },
      });
    });
  });

  describe('COLLAPSE_ALL_NAVIGATION_NODES', () => {
    it('should collapse default paths', () => {
      expect(
        reducer(
          {
            ...initialState,
            paths: {
              current: 'default',
              default: {
                DUMMY1: { open: true, hidden: false },
                DUMMY2: { open: false, hidden: false },
                DUMMY3: { open: true, hidden: false },
                DUMMY4: { open: false, hidden: false },
              },
              filtered: {
                DUMMY1: { open: true, hidden: false },
                DUMMY2: { open: false, hidden: false },
                DUMMY3: { open: true, hidden: false },
                DUMMY4: { open: false, hidden: false },
              },
            },
          },
          COLLAPSE_ALL_NAVIGATION_NODES(),
        ),
      ).toEqual({
        ...initialState,
        paths: {
          current: 'default',
          default: {
            DUMMY1: { open: false, hidden: false },
            DUMMY2: { open: false, hidden: false },
            DUMMY3: { open: false, hidden: false },
            DUMMY4: { open: false, hidden: false },
          },
          filtered: {
            DUMMY1: { open: true, hidden: false },
            DUMMY2: { open: false, hidden: false },
            DUMMY3: { open: true, hidden: false },
            DUMMY4: { open: false, hidden: false },
          },
        },
      });
    });
    it('should collapse filtered paths', () => {
      expect(
        reducer(
          {
            ...initialState,
            paths: {
              current: 'filtered',
              default: {
                DUMMY1: { open: true, hidden: true },
                DUMMY2: { open: false, hidden: true },
                DUMMY3: { open: true, hidden: true },
                DUMMY4: { open: false, hidden: true },
              },
              filtered: {
                DUMMY1: { open: true, hidden: true },
                DUMMY2: { open: false, hidden: true },
                DUMMY3: { open: true, hidden: true },
                DUMMY4: { open: false, hidden: true },
              },
            },
          },
          COLLAPSE_ALL_NAVIGATION_NODES(),
        ),
      ).toEqual({
        ...initialState,
        paths: {
          current: 'filtered',
          default: {
            DUMMY1: { open: true, hidden: true },
            DUMMY2: { open: false, hidden: true },
            DUMMY3: { open: true, hidden: true },
            DUMMY4: { open: false, hidden: true },
          },
          filtered: {
            DUMMY1: { open: false, hidden: true },
            DUMMY2: { open: false, hidden: true },
            DUMMY3: { open: false, hidden: true },
            DUMMY4: { open: false, hidden: true },
          },
        },
      });
    });
  });

  it('SET_NAVIGATION_FILTER_TEXT', () => {
    expect(reducer(initialState, SET_NAVIGATION_FILTER_TEXT('DUMMY'))).toEqual({
      ...initialState,
      filter: 'DUMMY',
    });
  });
  describe('FILTER_NAVIGATION_DATA', () => {
    it('should filter and set paths to filtered', () => {
      parseFilterMock.mockImplementationOnce(() => [['PARSED']]);
      applyFilterMock.mockImplementationOnce(() => ({ FILTERED: { open: true, hidden: false } }));
      expect(
        reducer(
          {
            ...initialState,
            data: mockData,
            filter: 'DUMMY_FILTER',
          },
          FILTER_NAVIGATION_DATA(),
        ),
      ).toEqual({
        ...initialState,
        data: mockData,
        filter: 'DUMMY_FILTER',
        haveNodes: true,
        paths: {
          ...initialState.paths,
          current: 'filtered',
          filtered: { FILTERED: { open: true, hidden: false } },
        },
      });
    });
    it('should filter and set paths to default', () => {
      parseFilterMock.mockImplementationOnce(() => []);
      applyFilterMock.mockImplementationOnce(() => ({ FILTERED: { open: true, hidden: false } }));
      expect(
        reducer(
          {
            ...initialState,
            data: mockData,
            filter: 'DUMMY_FILTER',
          },
          FILTER_NAVIGATION_DATA(),
        ),
      ).toEqual({
        ...initialState,
        data: mockData,
        filter: 'DUMMY_FILTER',
        filterError: true,
        haveNodes: true,
        paths: {
          ...initialState.paths,
          current: 'default',
          filtered: { FILTERED: { open: true, hidden: false } },
        },
      });
    });
  });

  it('should handle HIDE_MENU', () => {
    expect(reducer({ ...initialState, open: true }, HIDE_MENU())).toEqual(initialState);
  });

  describe('TOGGLE_MENU', () => {
    it('when open', () => {
      expect(reducer({ ...initialState, open: true }, TOGGLE_MENU())).toEqual(initialState);
    });
    it('when closed', () => {
      expect(reducer(initialState, TOGGLE_MENU())).toEqual({ ...initialState, open: true });
    });
  });

  describe('TOGGLE_FAVORITES', () => {
    it('when enabled', () => {
      expect(reducer({ ...initialState, favorites: true }, TOGGLE_FAVORITES())).toEqual(
        initialState,
      );
    });
    it('when disabled', () => {
      expect(reducer(initialState, TOGGLE_FAVORITES())).toEqual({
        ...initialState,
        favorites: true,
      });
    });
  });

  it('TOGGLE_FAVORITE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: [
            {
              shortName: 'test product short name 1',
              longName: 'test product long name 1',
              isFavorite: false,
            },
            {
              shortName: 'test product short name 2',
              longName: 'test product long name 2',
              isFavorite: false,
            },
          ],
        },
        TOGGLE_FAVORITE_FULFILLED({ ProductName: 'test product short name 1', IsFavorite: true }),
      ),
    ).toEqual({
      ...initialState,
      data: [
        {
          shortName: 'test product short name 1',
          longName: 'test product long name 1',
          isFavorite: true,
        },
        {
          shortName: 'test product short name 2',
          longName: 'test product long name 2',
          isFavorite: false,
        },
      ],
    });
  });
});
