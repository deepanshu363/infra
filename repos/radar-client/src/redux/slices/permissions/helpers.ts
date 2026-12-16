import { PermissionGroup, ProductUser } from './types';

export const sortProductUsers = (users: ProductUser[]) =>
  users.sort((a, b) => a.name.localeCompare(b.name));

export const updateGroupName = <T extends PermissionGroup<any, any>>(
  groups: T[],
  id: number,
  name: string,
) =>
  groups.map(g => {
    if (g.id === id) {
      return { ...g, name };
    }
    return g;
  });

export const updateUsersCount = <T extends PermissionGroup<any, any>>(
  groups: T[],
  id: number | undefined,
  count: number,
) =>
  groups.map(g => {
    if (g.id === id && typeof g.users !== 'undefined') {
      return { ...g, users: g.users + count };
    }
    return g;
  });

export const updatePermissionsCount = <T extends PermissionGroup<any, any>>(
  groups: T[],
  id: number | undefined,
  count: number,
) =>
  groups.map(g => {
    if (g.id === id) {
      return { ...g, permissions: g.permissions + count };
    }
    return g;
  });
