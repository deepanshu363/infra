import { LOGOUT, REAUTHENTICATE } from './user';
import { describe, it, expect } from 'vitest';

describe('Redux user actions', () => {
  it(`should create REAUTHENTICATE`, () => {
    expect(REAUTHENTICATE()).toEqual({ type: 'REAUTHENTICATE' });
  });
  it(`should create LOGOUT`, () => {
    expect(LOGOUT()).toEqual({ type: 'LOGOUT' });
  });
});
