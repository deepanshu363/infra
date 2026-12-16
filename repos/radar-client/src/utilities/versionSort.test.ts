import { coerce, compare, versionSort } from './versionSort';
import { describe, expect, it } from 'vitest';

describe('coerce', () => {
  const tests: [string | null | undefined, string | null][] = [
    ['1.2.3.4.5', '1.2.3.4.5'],
    ['v1.2.3.4.5', '1.2.3.4.5'],
    ['V1.2.3.4.5', '1.2.3.4.5'],
    ['v1.0.0', '1.0.0'],
    ['V1.0.0', '1.0.0'],
    ['1', '1'],
    ['v1', '1'],
    ['V1', '1'],
    ['1.0.0rc', '1.0.0'],
    ['1.2.3-beta', '1.2.3'],
    // invalid
    ['', null],
    [undefined, null],
    [null, null],
    ['1.', null],
    ['1.-1.0', null],
    ['abc', null],
    ['1.a.0', null],
  ];
  tests.forEach(([input, expected]) => {
    it(`should coerce ${input} to ${expected}`, () => {
      expect(coerce(input)).toEqual(expected);
    });
  });
});

describe('compare', () => {
  const tests: [string, string, number][] = [
    ['1.0.0', '1.0.0', 0],
    ['1.1.0', '1.0.0', -1],
    ['1.0.0', '1.1.0', 1],
    ['1.0.1', '1.0.0', -1],
    ['1.0.0', '1.0.1', 1],
    ['1.0', '1.0.0', 0],
    ['1.0.0', '1.1', 1],
  ];
  tests.forEach(([left, right, expected]) => {
    it(`should compare ${left} to ${right} and be ${expected}`, () => {
      expect(compare(left, right)).toEqual(expected);
    });
  });
});

describe('versionSort', () => {
  const input = [
    { longName: 'v1.0.0' },
    { longName: 'v1.1.0' },
    { longName: 'v1.0.1' },
    { longName: 'v12.7.0' },
    { longName: 'v3' },
    { longName: '12.5' },
    { longName: '4' },
    { longName: 'ZZZ' },
    { longName: null as unknown as string },
    { longName: null as unknown as string },
  ];
  const expected = [
    { longName: null },
    { longName: null },
    { longName: 'v12.7.0' },
    { longName: '12.5' },
    { longName: '4' },
    { longName: 'v3' },
    { longName: 'v1.1.0' },
    { longName: 'v1.0.1' },
    { longName: 'v1.0.0' },
    { longName: 'ZZZ' },
  ];
  it('should sort by prop', () => {
    expect(input.sort(versionSort(a => a.longName))).toEqual(expected);
  });
});
