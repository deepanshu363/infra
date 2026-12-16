import { filterColumn } from './builds';
import { describe, expect, it } from 'vitest';

describe('filterColumn', () => {
  const column = { DefaultSortColumn: false, Type: 'String' as const };
  it('should filter version column', () => {
    const filter = filterColumn({ product: 'DUMMY', component: 'DUMMY', version: '0.0.0' });
    expect(filter({ ...column, Name: 'ComponentVersion' })).toBeFalsy();
    expect(filter({ ...column, Name: 'Component' })).toBeTruthy();
  });
  it('should not filter version column', () => {
    const filter = filterColumn({ product: 'DUMMY', component: 'DUMMY' });
    expect(filter({ ...column, Name: 'ComponentVersion' })).toBeTruthy();
    expect(filter({ ...column, Name: 'Component' })).toBeTruthy();
  });
});
