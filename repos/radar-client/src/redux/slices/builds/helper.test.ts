import { describe, expect, it } from 'vitest';
import { addShortColumnNames, parseFilter } from './helpers';

const c = {
  Type: 'String' as const,
  DefaultSortColumn: false,
};

describe('addShortColumnNames', () => {
  it('should do nothing', () => {
    expect(addShortColumnNames([])).toEqual([]);
  });

  it('should add short names', () => {
    expect(
      addShortColumnNames([
        { ...c, Name: 'Abc' },
        { ...c, Name: 'Foo' },
      ]),
    ).toEqual([
      { ...c, Name: 'Abc', ShortName: 'a' },
      { ...c, Name: 'Foo', ShortName: 'f' },
    ]);
  });

  it('should add short names and handle case correctly', () => {
    expect(
      addShortColumnNames([
        { ...c, Name: 'Abc' },
        { ...c, Name: 'Abz' },
        { ...c, Name: 'Bde' },
      ]),
    ).toEqual([
      { ...c, Name: 'Abc', ShortName: 'a' },
      { ...c, Name: 'Abz', ShortName: 'b' },
      { ...c, Name: 'Bde', ShortName: 'd' },
    ]);
  });

  it('should add short names and not run out of characters', () => {
    expect(
      addShortColumnNames([
        { ...c, Name: 'BAR' },
        { ...c, Name: 'BAZ' },
        { ...c, Name: 'BAB' },
      ]),
    ).toEqual([
      { ...c, Name: 'BAR', ShortName: 'b' },
      { ...c, Name: 'BAZ', ShortName: 'a' },
      { ...c, Name: 'BAB', ShortName: 'c' },
    ]);
  });
});

const columns = [
  {
    ...c,
    Name: 'Test',
    ShortName: 't',
  },
];

describe('parseFilter', () => {
  [
    {
      from: '',
      to: [],
    },
    {
      from: '  foo  bar  ',
      to: [
        {
          Column: undefined,
          Criteria: 'foo',
        },
        {
          Column: undefined,
          Criteria: 'bar',
        },
      ],
    },
    {
      from: 'foo Test:bar',
      to: [
        {
          Column: undefined,
          Criteria: 'foo',
        },
        {
          Column: 'Test',
          Criteria: 'bar',
        },
      ],
    },
    {
      from: 'foo t:bar',
      to: [
        {
          Column: undefined,
          Criteria: 'foo',
        },
        {
          Column: 'Test',
          Criteria: 'bar',
        },
      ],
    },
    {
      from: 'foo::bar',
      to: [
        {
          Column: 'foo',
          Criteria: ':bar',
        },
      ],
    },
    {
      from: 'foo: :bar',
      to: [
        {
          Column: 'foo',
          Criteria: '',
        },
        {
          Column: '',
          Criteria: 'bar',
        },
      ],
    },
  ].forEach(test => {
    it(`should parse ${test.from}`, () => {
      expect(parseFilter(test.from, columns)).toEqual(test.to);
    });
  });
});
