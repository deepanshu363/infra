import { describe, expect, it } from 'vitest';
import {
  DISABLE_LOGIN,
  DROP_ALL_PRIVILEGES,
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
  GAIN_ALL_PRIVILEGES,
  LOGIN,
  LOGIN_FULFILLED,
  LOGIN_REJECTED,
  SET_SIGNIN_PASSWORD,
  SET_SIGNIN_USERNAME,
  initialState,
} from '.';
import reducer from '.';
import { UserPermissions } from './types';

const permissions: UserPermissions = {
  isRoot: false,
  global: [],
  productGroups: [],
};

describe('Redux user reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_USERNAME', () => {
    expect(reducer(initialState, FETCH_USERNAME())).toEqual({
      ...initialState,
      fetchingUsername: true,
    });
  });

  it('should handle FETCH_USERNAME_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingUsername: true,
        },
        FETCH_USERNAME_FULFILLED({ Username: 'foo' }),
      ),
    ).toEqual({
      ...initialState,
      username: 'foo',
      signInForm: {
        ...initialState.signInForm,
        initialised: true,
      },
    });
  });

  it('should handle FETCH_USERNAME_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingUsername: true,
        },
        FETCH_USERNAME_REJECTED('error'),
      ),
    ).toEqual(initialState);
  });

  it('should handle FETCH_USER_PERMISSIONS', () => {
    expect(reducer(initialState, FETCH_USER_PERMISSIONS())).toEqual({
      ...initialState,
      fetchingUserPermissions: true,
    });
  });

  it('should handle FETCH_USER_PERMISSIONS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingUserPermissions: true,
        },
        FETCH_USER_PERMISSIONS_FULFILLED(permissions),
      ),
    ).toEqual({
      ...initialState,
      userPermissions: permissions,
    });
  });

  it('should handle FETCH_USER_PERMISSIONS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingUserPermissions: true,
        },
        FETCH_USER_PERMISSIONS_REJECTED('fail'),
      ),
    ).toEqual(initialState);
  });

  it('should handle SET_SIGNIN_USERNAME', () => {
    expect(reducer(initialState, SET_SIGNIN_USERNAME('test username'))).toEqual({
      ...initialState,
      signInForm: { ...initialState.signInForm, username: 'test username' },
    });
  });

  it('should handle SET_SIGNIN_PASSWORD', () => {
    expect(reducer(initialState, SET_SIGNIN_PASSWORD('test password'))).toEqual({
      ...initialState,
      signInForm: { ...initialState.signInForm, password: 'test password' },
    });
  });

  it('should handle DISABLE_LOGIN', () => {
    expect(reducer(initialState, DISABLE_LOGIN())).toEqual({
      ...initialState,
      signInForm: { ...initialState.signInForm, managing: true },
    });
  });

  it('should handle LOGIN', () => {
    expect(reducer(initialState, LOGIN('test return url'))).toEqual({
      ...initialState,
      signInForm: {
        ...initialState.signInForm,
        managing: true,
        returnUrl: 'test return url',
      },
    });
  });

  it('should handle LOGIN_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          signInForm: {
            ...initialState.signInForm,
            managing: true,
            username: 'test username',
            password: 'test password',
          },
        },
        LOGIN_FULFILLED({ Token: 'test token', ExpiryDate: 'test expiry' }),
      ),
    ).toEqual(initialState);
  });

  it('should handle LOGIN_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          signInForm: {
            ...initialState.signInForm,
            managing: true,
          },
        },
        LOGIN_REJECTED('oops'),
      ),
    ).toEqual(initialState);
  });

  it('should handle DROP_ALL_PRIVILEGES', () => {
    expect(
      reducer(
        {
          ...initialState,
          userPermissions: {
            isRoot: true,
            global: ['foo', 'bar'],
            productGroups: [
              {
                name: 'group name',
                permissions: ['foo', 'bar'],
                productIds: [1, 2, 3],
              },
            ],
          },
        },
        DROP_ALL_PRIVILEGES(),
      ),
    ).toEqual(initialState);
  });

  it('should handle GAIN_ALL_PRIVILEGES', () => {
    expect(
      reducer(
        {
          ...initialState,
          userPermissions: {
            isRoot: false,
            global: ['foo', 'bar'],
            productGroups: [
              {
                name: 'group name',
                permissions: ['foo', 'bar'],
                productIds: [1, 2, 3],
              },
            ],
          },
        },
        GAIN_ALL_PRIVILEGES(),
      ),
    ).toEqual({
      ...initialState,
      userPermissions: {
        ...initialState.userPermissions,
        isRoot: true,
      },
    });
  });
});
