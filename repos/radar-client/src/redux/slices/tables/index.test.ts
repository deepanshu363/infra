import { describe, expect, it, vi } from 'vitest';
import { Item } from 'split-page-numbers';
import reducer, {
  INIT,
  initialState,
  SET_FILTER,
  SET_PAGE_FOCUS,
  SET_PAGE_NUMBER,
  SET_PAGE_SIZE,
  SET_SORT_ORDER,
} from '.';
import { TableState } from './types';

export const mockTable: TableState = {
  filter: '',
  id: 'DUMMY',
  pager: {
    number: 0,
    size: 10,
  },
  sortAscending: true,
  sortColumn: 'id',
};

const mockOther: TableState = {
  ...mockTable,
  id: 'OTHER',
};

const focus: Item = {
  key: '123',
  isGap: () => true,
  isNumber: () => false,
  isCurrent: true,
  asGap: vi.fn(),
  asNumber: vi.fn(),
};

describe('launchpad reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('INIT', () => {
    expect(
      reducer(
        [],
        INIT({
          id: 'DUMMY',
          payload: 'id',
        }),
      ),
    ).toEqual([mockTable]);
  });

  it('INIT should do nothing', () => {
    expect(reducer([mockTable, mockOther], INIT({ id: 'DUMMY', payload: 'xyz' }))).toEqual([
      mockTable,
      mockOther,
    ]);
  });

  it('SET_SORT_ORDER for new column', () => {
    expect(
      reducer([mockTable, mockOther], SET_SORT_ORDER({ id: 'DUMMY', payload: 'name' })),
    ).toEqual([{ ...mockTable, sortColumn: 'name' }, mockOther]);
  });

  it('SET_SORT_ORDER for same column', () => {
    expect(reducer([mockTable, mockOther], SET_SORT_ORDER({ id: 'DUMMY', payload: 'id' }))).toEqual(
      [{ ...mockTable, sortAscending: false }, mockOther],
    );
  });

  it('SET_SORT_ORDER for same column again', () => {
    expect(
      reducer(
        [{ ...mockTable, sortAscending: false }, mockOther],
        SET_SORT_ORDER({ id: 'DUMMY', payload: 'id' }),
      ),
    ).toEqual([mockTable, mockOther]);
  });

  it('SET_PAGE_SIZE', () => {
    expect(
      reducer(
        [{ ...mockTable, pager: { size: 11, number: 11, focus } }, mockOther],
        SET_PAGE_SIZE({ id: 'DUMMY', payload: 100 }),
      ),
    ).toEqual([{ ...mockTable, pager: { size: 100, number: 0 } }, mockOther]);
  });

  it('SET_PAGE_NUMBER', () => {
    expect(
      reducer(
        [{ ...mockTable, pager: { size: 11, number: 11, focus } }, mockOther],
        SET_PAGE_NUMBER({ id: 'DUMMY', payload: 100 }),
      ),
    ).toEqual([{ ...mockTable, pager: { size: 11, number: 100 } }, mockOther]);
  });

  it('SET_PAGE_FOCUS', () => {
    expect(
      reducer([mockTable, mockOther], SET_PAGE_FOCUS({ id: 'DUMMY', payload: focus })),
    ).toEqual([{ ...mockTable, pager: { size: 10, number: 0, focus } }, mockOther]);
  });

  it('SET_FILTER', () => {
    expect(
      reducer(
        [{ ...mockTable, pager: { size: 11, number: 11, focus } }, mockOther],
        SET_FILTER({ id: 'DUMMY', payload: 'VALUE' }),
      ),
    ).toEqual([{ ...mockTable, filter: 'VALUE', pager: { size: 11, number: 0 } }, mockOther]);
  });
});
