import { describe, expect, it } from 'vitest';
import {
  sortProductUsers,
  updateGroupName,
  updatePermissionsCount,
  updateUsersCount,
} from './helpers';
import { PermissionGroup } from './types';

describe('permissions helpers', () => {
  const groups: PermissionGroup<number, number>[] = [
    { id: 1, name: 'one', permissions: 1, users: 1, restricted: true },
    { id: 2, name: 'two', permissions: 2, users: 2, restricted: false },
  ];
  it('sortProductUsers', () => {
    expect(sortProductUsers([{ name: 'Z' }, { name: 'A' }] as any)).toEqual([
      { name: 'A' },
      { name: 'Z' },
    ]);
  });
  it('updateGroupName', () => {
    expect(updateGroupName(groups, 1, 'NEW_NAME')).toEqual([
      { id: 1, name: 'NEW_NAME', permissions: 1, users: 1, restricted: true },
      groups[1],
    ]);
  });
  it('updateUsersCount', () => {
    expect(updateUsersCount(groups, 1, 5)).toEqual([
      { id: 1, name: 'one', permissions: 1, users: 6, restricted: true },
      groups[1],
    ]);
  });
  it('updatePermissionsCount', () => {
    expect(updatePermissionsCount(groups, 1, 5)).toEqual([
      { id: 1, name: 'one', permissions: 6, users: 1, restricted: true },
      groups[1],
    ]);
  });
});
