import { describe, expect, it } from 'vitest';
import {
  applyFilter,
  defaultPaths,
  hasMatched,
  parseFilter,
  removeMatches,
  sortNodes,
} from './helpers';

const mockData = [
  {
    shortName: 'DUMMY 1',
    longName: 'DUMMY NODE 1',
    isFavorite: false,
  },
  {
    shortName: 'DUMMY 2',
    longName: 'DUMMY NODE 2',
    isFavorite: false,
    children: [],
  },
  {
    shortName: 'DUMMY 3',
    longName: 'DUMMY NODE 3',
    isFavorite: false,
    children: [
      {
        shortName: 'CHILD 1',
        longName: 'CHILD NODE 1',
        isFavorite: false,
        children: [
          {
            shortName: 'CHILD 2',
            longName: 'CHILD NODE 2',
            isFavorite: false,
          },
        ],
      },
    ],
  },
];

const openPaths = {
  '/Product/DUMMY 2': {
    open: true,
    hidden: true,
  },
  '/Product/DUMMY 3/Builds/CHILD 1': {
    open: true,
    hidden: false,
  },
};

describe('defaultPaths', () => {
  it('should return no paths', () => {
    expect(defaultPaths([], {})).toEqual({});
  });
  it('should return default paths', () => {
    expect(defaultPaths(mockData, {})).toEqual({
      '/Product/DUMMY 1': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 2': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 3': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 3/Builds/CHILD 1': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 3/Builds/CHILD 1/CHILD%202': {
        hidden: false,
        open: false,
      },
    });
  });
  it('should return default paths when some are already open', () => {
    expect(defaultPaths(mockData, openPaths)).toEqual({
      '/Product/DUMMY 1': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 2': {
        hidden: false,
        open: true,
      },
      '/Product/DUMMY 3': {
        hidden: false,
        open: false,
      },
      '/Product/DUMMY 3/Builds/CHILD 1': {
        hidden: false,
        open: true,
      },
      '/Product/DUMMY 3/Builds/CHILD 1/CHILD%202': {
        hidden: false,
        open: false,
      },
    });
  });
});

describe('parseFilter', () => {
  it('should return empty array', () => {
    expect(parseFilter('')).toEqual([]);
  });
  it('should discard some', () => {
    expect(parseFilter('A AB  ABC   ')).toEqual([['ab', 'abc']]);
  });
  it('should handle multiple conditions', () => {
    expect(parseFilter('A , , AB  ,ABC  ABCD ')).toEqual([['ab'], ['abc', 'abcd']]);
  });
});

describe('removeMatches', () => {
  const node = {
    shortName: 'FOO',
    longName: 'BAR',
    isFavorite: false,
  };
  it('should do nothing', () => {
    expect(removeMatches(node, [['abc'], ['bcd']])).toEqual([['abc'], ['bcd']]);
  });
});

describe('hasMatched', () => {
  it('should not have matched', () => {
    expect(hasMatched([['abc'], ['bcd']])).toBe(false);
  });
  it('should have matched', () => {
    expect(hasMatched([['abc'], []])).toBe(true);
  });
});

describe('applyFilter', () => {
  it('should apply filter, show node 3 only', () => {
    expect(applyFilter(mockData, [['3']])).toEqual({
      '/Product/DUMMY 1': { hidden: true, open: false },
      '/Product/DUMMY 2': { hidden: true, open: false },
      '/Product/DUMMY 3': { hidden: false, open: false },
      '/Product/DUMMY 3/Builds/CHILD 1': { hidden: false, open: false },
      '/Product/DUMMY 3/Builds/CHILD 1/CHILD%202': { hidden: false, open: false },
    });
  });
  it('should apply filter, show child 2 only', () => {
    expect(applyFilter(mockData, [['child 2']])).toEqual({
      '/Product/DUMMY 1': { hidden: true, open: false },
      '/Product/DUMMY 2': { hidden: true, open: false },
      '/Product/DUMMY 3': { hidden: false, open: true },
      '/Product/DUMMY 3/Builds/CHILD 1': { hidden: false, open: true },
      '/Product/DUMMY 3/Builds/CHILD 1/CHILD%202': { hidden: false, open: false },
    });
  });
  it('should apply filter, show child 1 and dummy 2', () => {
    expect(
      applyFilter(mockData, [
        ['child', '1'],
        ['dummy', '2'],
      ]),
    ).toEqual({
      '/Product/DUMMY 1': { hidden: true, open: false },
      '/Product/DUMMY 2': { hidden: false, open: false },
      '/Product/DUMMY 3': { hidden: false, open: true },
      '/Product/DUMMY 3/Builds/CHILD 1': { hidden: false, open: false },
      '/Product/DUMMY 3/Builds/CHILD 1/CHILD%202': { hidden: false, open: false },
    });
  });
});

describe('sortNodes', () => {
  it('should sort the navigation data', () => {
    expect(
      sortNodes([
        { longName: 'bcd', shortName: 'bcd', isFavorite: false },
        {
          longName: 'abc',
          shortName: 'abc',
          isFavorite: false,
          children: [
            { longName: 'v1.0.0', shortName: 'v1.0.0', isFavorite: false },
            { longName: 'v1.1.0', shortName: 'v1.1.0', isFavorite: false },
            { longName: 'v1.0.1', shortName: 'v1.0.1', isFavorite: false },
            { longName: 'v12.7.0', shortName: 'v12.7.0', isFavorite: false },
            { longName: 'v3', shortName: 'v3', isFavorite: false },
            { longName: '12.5', shortName: '12.5', isFavorite: false },
            { longName: '4', shortName: '4', isFavorite: false },
          ],
        },
      ]),
    ).toEqual([
      {
        shortName: 'abc',
        longName: 'abc',
        isFavorite: false,
        children: [
          { longName: 'v12.7.0', shortName: 'v12.7.0', isFavorite: false },
          { longName: '12.5', shortName: '12.5', isFavorite: false },
          { longName: '4', shortName: '4', isFavorite: false },
          { longName: 'v3', shortName: 'v3', isFavorite: false },
          { longName: 'v1.1.0', shortName: 'v1.1.0', isFavorite: false },
          { longName: 'v1.0.1', shortName: 'v1.0.1', isFavorite: false },
          { longName: 'v1.0.0', shortName: 'v1.0.0', isFavorite: false },
        ],
      },
      { shortName: 'bcd', longName: 'bcd', isFavorite: false },
    ]);
  });
});
