import { getRoutes } from '../routes/App';
import { getRoot, parseLocation, parseRoutes } from './breadcrumbs';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

describe('breadcrumbs', () => {
  let backup_env: string | undefined;
  let backup_version: string | undefined;
  beforeEach(() => {
    backup_env = process.env.VITE_APP_ENV;
    backup_version = process.env.VITE_APP_VERSION;
    process.env.VITE_APP_VERSION = '0.0.0';
  });
  afterEach(() => {
    process.env.VITE_APP_ENV = backup_env;
    process.env.VITE_APP_VERSION = backup_version;
  });

  describe('parseRoutes', () => {
    it('should parse routes', () => {
      expect(parseRoutes(getRoutes())).toMatchSnapshot();
    });
  });

  describe('getRoot', () => {
    it('should get local root', () => {
      process.env.VITE_ENVIRONMENT = 'local';
      expect(getRoot()).toMatchSnapshot();
    });
    it('should get dev root', () => {
      process.env.VITE_ENVIRONMENT = 'development';
      expect(getRoot()).toMatchSnapshot();
    });
    it('should get qa root', () => {
      process.env.VITE_ENVIRONMENT = 'staging';
      expect(getRoot()).toMatchSnapshot();
    });
    it('should get prod root', () => {
      process.env.VITE_ENVIRONMENT = 'production';
      expect(getRoot()).toMatchSnapshot();
    });
  });

  describe('parseLocation', () => {
    const tests = [
      {
        pathname: '/Dummy',
        expected: [],
      },
      {
        pathname: '/Admin',
        expected: [{ to: '/Admin', children: 'Admin' }],
      },
      {
        pathname: '/Admin/Users',
        expected: [
          { to: '/Admin', children: 'Admin' },
          { to: '/Admin/Users', children: 'Users' },
        ],
      },
      {
        pathname: '/Product/DUMMY',
        expected: [{ to: '/Product/DUMMY', children: 'DUMMY' }],
      },
    ];
    tests.forEach(test => {
      it('should parse location', () => {
        expect(parseLocation(test.pathname)).toEqual([
          { to: '/', children: 'Radar 0.0.0' },
          ...test.expected,
        ]);
      });
    });
  });
});
