import { afterEach, beforeEach, expect, vi } from 'vitest';
import { deleteToken } from '../../../utilities/cookies';
import { epicTester } from '../../../test/epicTester';
import { REAUTHENTICATE } from '../../actions/user';
import { reauthenticateEpic } from '../user/reauthenticateEpic';

vi.mock('../../../utilities/cookies', () => ({
  deleteToken: vi.fn(),
}));

const originalLocation = window.location;
const locationSpy = vi.fn();

beforeEach(() => {
  delete (window as any).location;
  window.location = {
    pathname: '/path',
    hash: '#here',
    replace: locationSpy,
  } as any;
});

afterEach(() => {
  window.location = originalLocation;
});

epicTester({ reauthenticateEpic }, [
  {
    name: 'Should delete token and redirect',
    state: {},
    hot: [
      'ab',
      {
        a: REAUTHENTICATE(),
        b: REAUTHENTICATE(),
      },
    ],
    cold: ['-'],
    output: [
      '(ab|)',
      {
        a: { type: 'CANCEL', payload: undefined },
        b: { type: 'EMPTY', payload: undefined },
      },
    ],
    effect: () => {
      expect(deleteToken).toHaveBeenCalledTimes(1);
      expect(deleteToken).toHaveBeenCalledWith();
      expect(locationSpy).toHaveBeenCalledTimes(1);
      expect(locationSpy).toHaveBeenCalledWith('/Auth/SignIn?Next=%2Fpath%23here');
    },
  },
]);
