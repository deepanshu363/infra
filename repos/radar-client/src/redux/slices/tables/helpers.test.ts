import { describe, expect, it } from 'vitest';
import { ActiveUser, mockContext } from '../../../routes/Common/MemoryTable/mocks';
import { apply, count, filter, getDataColumns, parseFilter, some } from './helpers';
import { ParsedQuery, TableState } from './types';

describe('tables helpers', () => {
  describe('applying state to data', () => {
    const config = getDataColumns(mockContext.columns);
    const state = ({
      id = 'test',
      sortColumn = 'AAA',
      sortAscending = true,
      filter = '',
      pager = {
        number: 0,
        size: 10,
      },
    }: Partial<TableState> = {}): TableState => ({
      id,
      sortColumn,
      sortAscending,
      filter,
      pager,
    });
    const data: ActiveUser[] = [
      { id: 1, name: 'a1', email: 'b1', lastLogin: 'never', active: false },
      { id: 2, name: 'a1', email: 'b1, b2', lastLogin: 'never', active: true },
      { id: 3, name: 'a1', email: 'b3, b4, b5', lastLogin: 'never', active: true },
      { id: 4, name: 'a1', email: 'b2', lastLogin: 'never', active: true },
      { id: 5, name: 'a2', email: null, lastLogin: 'never', active: true },
      { id: 6, name: 'c:a2', email: null, lastLogin: 'never', active: true },
    ];
    const queries = [
      {
        query: '',
        parsed: { All: [], Columns: { id: [], name: [], email: [], lastLogin: [], active: [] } },
        data,
      },
      {
        query: 'id: n:',
        parsed: {
          All: [],
          Columns: { id: [''], name: [''], email: [], lastLogin: [], active: [] },
        },
        data,
      },
      {
        query: 'b2',
        parsed: {
          All: ['b2'],
          Columns: { id: [], name: [], email: [], lastLogin: [], active: [] },
        },
        data: [
          { id: 2, name: 'a1', email: 'b1, b2', lastLogin: 'never', active: true },
          { id: 4, name: 'a1', email: 'b2', lastLogin: 'never', active: true },
        ],
      },
      {
        query: 'b2 n:a1 e:b1',
        parsed: {
          All: ['b2'],
          Columns: { id: [], name: ['a1'], email: ['b1'], lastLogin: [], active: [] },
        },
        data: [{ id: 2, name: 'a1', email: 'b1, b2', lastLogin: 'never', active: true }],
      },
      {
        query: 'name:a1 email:b2',
        parsed: {
          All: [],
          Columns: { id: [], name: ['a1'], email: ['b2'], lastLogin: [], active: [] },
        },
        data: [
          { id: 2, name: 'a1', email: 'b1, b2', lastLogin: 'never', active: true },
          { id: 4, name: 'a1', email: 'b2', lastLogin: 'never', active: true },
        ],
      },
      {
        query: 'n: n:a1 name:a1 e: e:b3 email:b4',
        parsed: {
          All: [],
          Columns: {
            id: [],
            name: ['', 'a1', 'a1'],
            email: ['', 'b3', 'b4'],
            lastLogin: [],
            active: [],
          },
        },
        data: [{ id: 3, name: 'a1', email: 'b3, b4, b5', lastLogin: 'never', active: true }],
      },
      {
        query: 'c:a2',
        parsed: {
          All: ['c:a2'],
          Columns: { id: [], name: [], email: [], lastLogin: [], active: [] },
        },
        data: [{ id: 6, name: 'c:a2', email: null, lastLogin: 'never', active: true }],
      },
      {
        query: 'klm',
        parsed: {
          All: ['klm'],
          Columns: { id: [], name: [], email: [], lastLogin: [], active: [] },
        },
        data: [],
      },
    ];
    queries.forEach(q => {
      let parsed: ParsedQuery<any>;
      it(`should parse query ${q.query}`, () => {
        parsed = parseFilter(config, q.query);
        expect(parsed).toEqual(q.parsed);
      });
      it(`should filter query ${q.query}`, () => {
        expect(filter(config, parsed, data)).toEqual(q.data);
      });
      it(`should count query ${q.query}`, () => {
        expect(count(data, state({ filter: q.query }), mockContext)).toBe(q.data.length);
      });
      it(`should check query ${q.query}`, () => {
        expect(some(data, state({ filter: q.query }), mockContext)).toBe(Boolean(q.data.length));
      });
    });
    it('should process empty dataset', () => {
      const parsed = parseFilter(config, '');
      expect(filter(config, parsed, [])).toEqual([]);
      expect(count([], state(), mockContext)).toBe(0);
      expect(some([], state(), mockContext)).toBe(false);
    });
    describe('apply', () => {
      it('should apply empty state', () => {
        expect(apply([], state(), mockContext)).toEqual([]);
      });
      it('should apply empty state', () => {
        expect(apply([], null as any, mockContext)).toEqual([]);
      });
      const [a, b, c, d, e, f] = data;
      [
        { state: {}, data },
        { state: { sortColumn: undefined }, data },
        { state: { sortColumn: 'active' }, data: [a, b, c, d, e, f] },
        { state: { sortColumn: 'active', sortAscending: false }, data: [b, c, d, e, f, a] },
        { state: { sortColumn: 'id' }, data: [a, b, c, d, e, f] },
        { state: { sortColumn: 'id', sortAscending: false }, data: [f, e, d, c, b, a] },
        { state: { sortColumn: 'name' }, data: [a, b, c, d, e, f] },
        { state: { sortColumn: 'name', sortAscending: false }, data: [f, e, a, b, c, d] },
        { state: { sortColumn: 'lastLogin' }, data: [a, b, c, d, e, f] },
        { state: { sortColumn: 'lastLogin', sortAscending: false }, data: [a, b, c, d, e, f] },
        { state: { sortColumn: 'email' }, data: [a, b, d, c, e, f] },
        { state: { sortColumn: 'email', sortAscending: false }, data: [e, f, c, d, b, a] },
        { state: { pager: { number: 0, size: 3 } }, data: [a, b, c] },
        { state: { pager: { number: 1, size: 4 } }, data: [e, f] },
        { state: { sortColumn: 'email', pager: { number: 0, size: 3 } }, data: [a, b, d] },
        { state: { sortColumn: 'email', pager: { number: 1, size: 4 } }, data: [e, f] },
        {
          state: { sortColumn: 'email', sortAscending: false, pager: { number: 0, size: 3 } },
          data: [e, f, c],
        },
        {
          state: { sortColumn: 'email', sortAscending: false, pager: { number: 1, size: 4 } },
          data: [b, a],
        },
        {
          state: { filter: 'b2', sortColumn: 'email', pager: { number: 0, size: 3 } },
          data: [b, d],
        },
        { state: { filter: 'b2', sortColumn: 'email', pager: { number: 1, size: 4 } }, data: [] },
        {
          state: {
            filter: 'b2',
            sortColumn: 'email',
            sortAscending: false,
            pager: { number: 0, size: 3 },
          },
          data: [d, b],
        },
      ].forEach(test => {
        it(`should apply state ${JSON.stringify(test.state)}`, () => {
          expect(apply(data, state(test.state), mockContext)).toEqual(test.data);
        });
      });
    });
  });
});
