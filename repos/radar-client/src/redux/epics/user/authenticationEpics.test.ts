import { authenticationEpics } from './authenticationEpics';
import { combineEpics } from 'redux-observable';
import { deleteToken, setToken } from '../../../utilities/cookies';
import { epicTester } from '../../../test/epicTester';
import { expect, vi } from 'vitest';
import { LOGIN_FULFILLED, LOGIN_REJECTED } from '../../slices/user';
import { LOGOUT } from '../../actions/user';
import { navigate } from 'wouter/use-browser-location';
import { TOAST_ERROR, TOAST_INFO } from '../../slices/toast';

vi.mock('wouter/use-browser-location', () => ({
  navigate: vi.fn(),
}));

vi.mock('../../../utilities/cookies', () => ({
  setToken: vi.fn(),
  getToken: vi.fn(),
  deleteToken: vi.fn(),
}));

const authenticationEpic = combineEpics(...authenticationEpics);

epicTester({ authenticationEpic }, [
  {
    name: 'set token and redirect from LOGIN_FULFILLED',
    hot: [
      'a',
      {
        a: LOGIN_FULFILLED({
          Token: 'test token',
          ExpiryDate: 'test date',
        }),
      },
    ],
    state: { user: { signInForm: { returnUrl: 'http://example.com/' } } },
    output: ['', {}],
    effect: () => {
      expect(setToken).toHaveBeenCalledTimes(1);
      expect(setToken).toHaveBeenCalledWith('test token');
      expect(navigate).toHaveBeenCalledTimes(1);
      expect(navigate).toHaveBeenCalledWith('http://example.com/');
    },
  },
  {
    name: 'map from LOGIN_REJECTED to TOAST_ERROR',
    hot: ['a', { a: LOGIN_REJECTED('oops') }],
    output: ['a', { a: TOAST_ERROR({ title: 'oops' }) }],
  },
  {
    name: 'LOGOUT deletes the token and shows TOAST_INFO',
    hot: ['a', { a: LOGOUT() }],
    output: [
      '(ab)',
      {
        a: { type: 'EMPTY', payload: '' },
        b: TOAST_INFO({ title: 'You have been signed out.' }),
      },
    ],
    effect: () => {
      expect(deleteToken).toHaveBeenCalledTimes(1);
      expect(deleteToken).toHaveBeenCalledWith();
    },
  },
]);
