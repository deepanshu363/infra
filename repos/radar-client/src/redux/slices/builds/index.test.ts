import { beforeEach, describe, expect, it, vi } from 'vitest';
import reducer, {
  BUILDS_TABLE_RESET,
  BUILDS_TABLE_SET_FILTER,
  BUILDS_TABLE_SET_PAGE_FOCUS,
  BUILDS_TABLE_SET_PAGE_NUMBER,
  BUILDS_TABLE_SET_PAGE_SIZE,
  BUILDS_TABLE_SET_SORT_COLUMN,
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
  initialState,
} from '.';
import { addShortColumnNames } from './helpers';

vi.mock('./helpers', () => ({
  addShortColumnNames: vi.fn().mockImplementation(val => val),
}));

const location = {
  product: 'PRODUCT',
  component: 'COMPONENT',
  version: 'VERSION',
};
const columns = [
  {
    Name: 'DUMMY',
    Type: 'String' as const,
    DefaultSortColumn: false,
  },
  {
    Name: 'Default',
    Type: 'String' as const,
    DefaultSortColumn: true,
  },
];
const focus = {
  key: 'DUMMY',
  isCurrent: true,
  isNumber: vi.fn(),
  isGap: vi.fn(),
  asNumber: vi.fn(),
  asGap: vi.fn(),
};

describe('builds reducer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_BUILDS without payload', () => {
    expect(reducer(initialState, FETCH_BUILDS())).toEqual({
      ...initialState,
      fetching: true,
    });
  });

  it('FETCH_BUILDS with payload', () => {
    expect(
      reducer(
        {
          ...initialState,
          pager: {
            ...initialState.pager,
            number: 15,
            focus,
          },
        },
        FETCH_BUILDS(location),
      ),
    ).toEqual({
      ...initialState,
      location,
      fetching: true,
    });
  });

  describe('FETCH_BUILDS_FULFILLED', () => {
    const payload = {
      Builds: [1, 2, 3],
      Columns: columns,
      Count: 123,
    };
    it('should use default sort column', () => {
      expect(
        reducer(
          {
            ...initialState,
            fetching: true,
          },
          FETCH_BUILDS_FULFILLED(payload),
        ),
      ).toEqual({
        ...initialState,
        builds: payload.Builds,
        columns: payload.Columns,
        count: payload.Count,
        sortColumn: 'Default',
      });
      expect(addShortColumnNames).toHaveBeenCalledTimes(1);
      expect(addShortColumnNames).toHaveBeenCalledWith(payload.Columns);
    });
    it('should use existing sort column', () => {
      expect(
        reducer(
          {
            ...initialState,
            fetching: true,
            sortColumn: 'DUMMY',
          },
          FETCH_BUILDS_FULFILLED(payload),
        ),
      ).toEqual({
        ...initialState,
        builds: payload.Builds,
        columns: payload.Columns,
        count: payload.Count,
        sortColumn: 'DUMMY',
      });
      expect(addShortColumnNames).toHaveBeenCalledTimes(1);
      expect(addShortColumnNames).toHaveBeenCalledWith(payload.Columns);
    });
  });

  it('FETCH_BUILDS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
        },
        FETCH_BUILDS_REJECTED('OOPS!'),
      ),
    ).toEqual({
      ...initialState,
      error: 'OOPS!',
    });
  });

  it('BUILDS_TABLE_SET_PAGE_NUMBER', () => {
    expect(
      reducer(
        {
          ...initialState,
          pager: {
            ...initialState.pager,
            number: 3,
            focus,
          },
        },
        BUILDS_TABLE_SET_PAGE_NUMBER(5),
      ),
    ).toEqual({
      ...initialState,
      pager: {
        ...initialState.pager,
        number: 5,
      },
    });
  });

  it('BUILDS_TABLE_SET_PAGE_FOCUS', () => {
    expect(reducer(initialState, BUILDS_TABLE_SET_PAGE_FOCUS(focus))).toEqual({
      ...initialState,
      pager: {
        ...initialState.pager,
        focus,
      },
    });
  });

  it('BUILDS_TABLE_SET_PAGE_SIZE', () => {
    expect(
      reducer(
        {
          ...initialState,
          pager: {
            size: 33,
            number: 3,
            focus,
          },
        },
        BUILDS_TABLE_SET_PAGE_SIZE(50),
      ),
    ).toEqual({
      ...initialState,
      pager: {
        ...initialState.pager,
        size: 50,
      },
    });
  });

  describe('BUILDS_TABLE_SET_SORT_COLUMN', () => {
    it('should set when column different', () => {
      expect(
        reducer(
          {
            ...initialState,
            pager: {
              ...initialState.pager,
              number: 3,
              focus,
            },
          },
          BUILDS_TABLE_SET_SORT_COLUMN('ABC'),
        ),
      ).toEqual({
        ...initialState,
        sortColumn: 'ABC',
      });
    });
    it('should toggle sort order when column different', () => {
      expect(
        reducer(
          {
            ...initialState,
            pager: {
              ...initialState.pager,
              number: 3,
              focus,
            },
            sortColumn: 'ABC',
          },
          BUILDS_TABLE_SET_SORT_COLUMN('ABC'),
        ),
      ).toEqual({
        ...initialState,
        sortColumn: 'ABC',
        sortAscending: true,
      });
    });
  });

  it('BUILDS_TABLE_SET_FILTER', () => {
    expect(
      reducer(
        {
          ...initialState,
          pager: {
            ...initialState.pager,
            number: 3,
            focus,
          },
        },
        BUILDS_TABLE_SET_FILTER('FILTER'),
      ),
    ).toEqual({
      ...initialState,
      filter: 'FILTER',
    });
  });

  it('BUILDS_TABLE_RESET', () => {
    expect(
      reducer(
        {
          location,
          builds: [1, 2, 3],
          columns,
          count: 1,
          fetching: true,
          error: 'ERROR',
          sortColumn: 'SORTCOLUMN',
          sortAscending: true,
          pager: {
            number: 2,
            focus,
            size: 3,
          },
          filter: 'FILTER',
        },
        BUILDS_TABLE_RESET(),
      ),
    ).toEqual({
      ...initialState,
      columns,
      sortColumn: 'SORTCOLUMN',
      sortAscending: true,
      filter: 'FILTER',
      pager: {
        ...initialState.pager,
        size: 3,
      },
    });
  });
});
