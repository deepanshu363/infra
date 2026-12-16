import { getToken, deleteToken } from './cookies';
import cookie from 'js-cookie';
import { MockedFunction, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('js-cookie', () => ({
  default: {
    get: vi.fn(),
    remove: vi.fn(),
  },
}));

type GetCookie = (name: string) => string | undefined;
const getMock = cookie.get as GetCookie as MockedFunction<GetCookie>;

describe('cookies', () => {
  describe('getToken', () => {
    beforeEach(() => {
      vi.clearAllMocks();
    });
    it('should return undefined if no value', () => {
      expect(getToken()).not.toBeDefined();
      expect(cookie.get).toHaveBeenCalledTimes(1);
      expect(cookie.get).toHaveBeenCalledWith('AuthToken');
    });
    it('should return decoded value', () => {
      getMock.mockImplementation(() => 'DUMMY%2f');
      expect(getToken()).toBe('DUMMY/');
      expect(cookie.get).toHaveBeenCalledTimes(1);
      expect(cookie.get).toHaveBeenCalledWith('AuthToken');
    });
  });
  describe('deleteToken', () => {
    it('should delete value', () => {
      deleteToken();
      expect(cookie.remove).toHaveBeenCalledTimes(1);
      expect(cookie.remove).toHaveBeenCalledWith('AuthToken', {
        domain: '.radar-dev.orbit.corp.entsec.com',
        path: '/',
      });
    });
  });
});
