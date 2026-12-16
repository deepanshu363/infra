import { describe, expect, it } from 'vitest';
import { InputDataColumn } from '../types';
import { TableBuilder } from '.';

class TableBuilderTester<T> extends TableBuilder<T> {
  _getLongColumnName(column: InputDataColumn<T>) {
    return this.getLongColumnName(column);
  }
}
const defaultColumn = {
  ascending: expect.any(Function),
  descending: expect.any(Function),
  map: expect.any(Function),
  render: expect.any(Function),
  sort: expect.any(Function),
  style: {},
  title: expect.any(Function),
};

describe('TableBuilder', () => {
  describe('getLongColumnName', () => {
    type TestType = {
      '': string;
      FirstName: string;
      FooBar: string;
    };
    const tests: InputDataColumn<TestType>[] = [
      { long: 'name', field: '' },
      { field: 'FirstName' },
      { human: 'First Name', field: 'FooBar' },
    ];
    tests.forEach(column => {
      const builder = new TableBuilderTester<TestType>();
      it(`should get long name for ${JSON.stringify(column)}`, () => {
        expect(builder._getLongColumnName(column)).toBe('name');
      });
    });
    it(`should throw when unable to get long name`, () => {
      const builder = new TableBuilderTester<{ ' ': string }>();
      expect(() => builder._getLongColumnName({ field: ' ' })).toThrow(
        'Failed to create long name for memory table column',
      );
    });
    it(`should throw for virtual columns`, () => {
      const builder = new TableBuilderTester<TestType>();
      expect(() => builder._getLongColumnName({ field: '' })).toThrow(
        'Cannot get long name for virtual column',
      );
    });
  });
  describe('addRequiredColumnNames', () => {
    it('should do nothing', () => {
      const builder = new TableBuilderTester();
      expect(builder.finalize()).toEqual([]);
    });
    it('should add short names', () => {
      const builder = new TableBuilderTester<{ Abc: string; Foo: string }>();
      builder.STRING({ field: 'Abc' });
      builder.STRING({ field: 'Foo' });
      expect(builder.finalize()).toEqual([
        { ...defaultColumn, field: 'Abc', header: 'Abc', human: 'Abc', long: 'abc', short: 'a' },
        { ...defaultColumn, field: 'Foo', header: 'Foo', human: 'Foo', long: 'foo', short: 'f' },
      ]);
    });
    it('should add short names and handle case correctly', () => {
      const builder = new TableBuilderTester<{ Abc: string; Abz: string; Plc: string }>();
      builder.STRING({ field: 'Abc' });
      builder.STRING({ field: 'Abz', human: 'Apple' });
      builder.STRING({ field: 'Plc' });
      expect(builder.finalize()).toEqual([
        { ...defaultColumn, field: 'Abc', header: 'Abc', human: 'Abc', long: 'abc', short: 'a' },
        {
          ...defaultColumn,
          field: 'Abz',
          header: 'Apple',
          human: 'Apple',
          long: 'apple',
          short: 'p',
        },
        { ...defaultColumn, field: 'Plc', header: 'Plc', human: 'Plc', long: 'plc', short: 'l' },
      ]);
    });
    it('should add short fields and not run out of characters', () => {
      const builder = new TableBuilderTester<{ BarBaq: string; BazBay: string; BabBac: string }>();
      builder.STRING({ field: 'BarBaq' });
      builder.STRING({ field: 'BazBay', human: 'Banana' });
      builder.STRING({ field: 'BabBac' });

      expect(builder.finalize()).toEqual([
        {
          ...defaultColumn,
          field: 'BarBaq',
          header: 'Bar Baq',
          human: 'Bar Baq',
          long: 'baq',
          short: 'b',
        },
        {
          ...defaultColumn,
          field: 'BazBay',
          header: 'Banana',
          human: 'Banana',
          long: 'banana',
          short: 'a',
        },
        {
          ...defaultColumn,
          field: 'BabBac',
          header: 'Bab Bac',
          human: 'Bab Bac',
          long: 'bac',
          short: 'c',
        },
      ]);
    });
  });
});
