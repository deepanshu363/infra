import { describe, expect, it } from 'vitest';
import {
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
  SET_CREDENTIAL_DESCRIPTION,
  SET_CREDENTIAL_ID,
  SET_CREDENTIAL_SECRET,
  SET_CREDENTIAL_TYPE,
  SET_CREDENTIAL_USERNAME,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
  initialState,
} from '.';
import reducer from '.';
import { Credential, VaultState } from './types';

const customCredential: Credential = {
  Access: null,
  Id: 'test id 1',
  Available: true,
  Custom: true,
  Description: 'test description 1',
  Optional: true,
  Secret: null,
  Type: 'usernamePassword',
  Username: 'test user 1',
};

const configuredCredential: Credential = {
  Access: null,
  Id: 'test id 2',
  Available: true,
  Custom: false,
  Description: 'test description 2',
  Optional: true,
  Secret: null,
  Type: 'usernamePassword',
  Username: 'test user 1',
};

describe('Redux vault reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_CREDENTIALS', () => {
    expect(
      reducer(
        { ...initialState, productId: 123, data: [customCredential] },
        FETCH_CREDENTIALS(123),
      ),
    ).toEqual({
      ...initialState,
      productId: 123,
      fetching: true,
      data: [customCredential],
    });
  });

  it('should handle FETCH_CREDENTIALS with product change', () => {
    expect(
      reducer(
        { ...initialState, productId: 234, data: [customCredential] },
        FETCH_CREDENTIALS(123),
      ),
    ).toEqual({
      ...initialState,
      productId: 123,
      fetching: true,
      data: [],
    });
  });

  it('should handle FETCH_CREDENTIALS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
        },
        FETCH_CREDENTIALS_FULFILLED([customCredential, configuredCredential]),
      ),
    ).toEqual({
      ...initialState,
      data: [customCredential, configuredCredential],
    });
  });
  it('should handle FETCH_CREDENTIALS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
        },
        FETCH_CREDENTIALS_REJECTED('error'),
      ),
    ).toEqual({ ...initialState, error: 'error' });
  });

  it('should handle CREATE_CREDENTIAL', () => {
    expect(reducer(initialState, CREATE_CREDENTIAL())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle CREATE_CREDENTIAL_FULFILLED for custom', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
        },
        CREATE_CREDENTIAL_FULFILLED(customCredential),
      ),
    ).toEqual({
      ...initialState,
      data: [customCredential],
    });
  });
  it('should handle CREATE_CREDENTIAL_FULFILLED for configured', () => {
    const updated = {
      ...configuredCredential,
      Description: 'updated',
    };
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: [customCredential, configuredCredential],
        },
        CREATE_CREDENTIAL_FULFILLED(updated),
      ),
    ).toEqual({
      ...initialState,
      data: [customCredential, updated],
    });
  });
  it('should handle CREATE_CREDENTIAL_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
        },
        CREATE_CREDENTIAL_REJECTED('error'),
      ),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_CREDENTIAL', () => {
    expect(reducer(initialState, UPDATE_CREDENTIAL())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle UPDATE_CREDENTIAL_FULFILLED', () => {
    const updated = {
      ...configuredCredential,
      Description: 'updated',
    };
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: [customCredential, configuredCredential],
        },
        UPDATE_CREDENTIAL_FULFILLED(updated),
      ),
    ).toEqual({
      ...initialState,
      data: [customCredential, updated],
    });
  });
  it('should handle UPDATE_CREDENTIAL_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
        },
        UPDATE_CREDENTIAL_REJECTED('error'),
      ),
    ).toEqual(initialState);
  });

  it('should handle DELETE_CREDENTIAL', () => {
    expect(reducer(initialState, DELETE_CREDENTIAL(customCredential))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle DELETE_CREDENTIAL_FULFILLED for custom', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: [configuredCredential, customCredential],
        },
        DELETE_CREDENTIAL_FULFILLED(customCredential),
      ),
    ).toEqual({
      ...initialState,
      data: [configuredCredential],
    });
  });
  it('should handle DELETE_CREDENTIAL_FULFILLED for configured', () => {
    const deleted = {
      ...configuredCredential,
      Available: false,
    };
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: [customCredential, configuredCredential],
        },
        DELETE_CREDENTIAL_FULFILLED(deleted),
      ),
    ).toEqual({
      ...initialState,
      data: [customCredential, deleted],
    });
  });
  it('should handle DELETE_CREDENTIAL_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
        },
        DELETE_CREDENTIAL_REJECTED('error'),
      ),
    ).toEqual(initialState);
  });

  it('should handle SET_CREDENTIAL_TYPE', () => {
    expect(reducer(initialState, SET_CREDENTIAL_TYPE('sshUserPrivateKey'))).toEqual({
      ...initialState,
      credential: { ...initialState.credential, Type: 'sshUserPrivateKey' },
    });
  });
  it('should handle SET_CREDENTIAL_TYPE invalid', () => {
    const state: VaultState = {
      ...initialState,
      credential: { ...initialState.credential, Type: 'sshUserPrivateKey' },
    };
    expect(reducer(state, SET_CREDENTIAL_TYPE('invalid'))).toEqual(state);
  });

  it('should handle SET_CREDENTIAL_ID', () => {
    expect(reducer(initialState, SET_CREDENTIAL_ID('DUMMY'))).toEqual({
      ...initialState,
      credential: { ...initialState.credential, Id: 'DUMMY' },
    });
  });
  it('should handle SET_CREDENTIAL_DESCRIPTION', () => {
    expect(reducer(initialState, SET_CREDENTIAL_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      credential: { ...initialState.credential, Description: 'DUMMY' },
    });
  });
  it('should handle SET_CREDENTIAL_USERNAME', () => {
    expect(reducer(initialState, SET_CREDENTIAL_USERNAME('DUMMY'))).toEqual({
      ...initialState,
      credential: { ...initialState.credential, Username: 'DUMMY' },
    });
  });
  it('should handle SET_CREDENTIAL_SECRET', () => {
    expect(reducer(initialState, SET_CREDENTIAL_SECRET('DUMMY'))).toEqual({
      ...initialState,
      credential: { ...initialState.credential, Secret: 'DUMMY' },
    });
  });
});
