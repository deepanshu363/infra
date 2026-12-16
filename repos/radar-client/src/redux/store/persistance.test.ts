import { MockedFunction, describe, expect, it, vi } from 'vitest';
import {
  initialState,
  SET_NAVIGATION_FILTER_TEXT,
  SET_NAVIGATION_WIDTH,
  TOGGLE_FAVORITES,
  TOGGLE_NAVIGATION,
} from '../slices/navigation';
import { createDebouncedMiddleware } from './factory';
import { getPersistanceMiddlewares, getPreloadedState, str2int } from './persistance';
import { SET_DARK_THEME } from '../slices/theme';

vi.mock('./factory', () => ({ createDebouncedMiddleware: vi.fn() }));

describe('str2int', () => {
  const tests: [string, number][] = [
    // invalid
    [undefined, 123],
    [null, 123],
    ['', 123],
    [' ', 123],
    ['\n', 123],
    ['\t', 123],
    ['\r', 123],
    ['[]', 123],
    ['{}', 123],
    ['undefined', 123],
    ['null', 123],
    ['NaN', 123],
    ['Infinity', 123],
    ['true', 123],
    ['false', 123],
    ['crap', 123],
    // invalid, also wrong type
    [[] as unknown as any, 123],
    [{} as unknown as any, 123],
    [Infinity as unknown as any, 123],
    [true as unknown as any, 123],
    [false as unknown as any, 123],
    // valid
    ['-0', -0],
    ['000', 0],
    ['1', 1],
    ['-1', -1],
    ['1,000', 1],
    ['10.10', 10],
    ['12345', 12345],
    ['3 bananas', 3],
    ['7 🍍s', 7],
  ];
  tests.forEach(test => {
    it(`should parse '${test[0]}' as '${test[1]}'`, () => {
      expect(str2int(test[0], 123)).toBe(test[1]);
    });
  });
});

describe('getPreloadedState', () => {
  it('should match navigation', () => {
    expect(getPreloadedState()).toEqual({ navigation: initialState, theme: false });
  });
  it('should load from localStorage', () => {
    vi.spyOn(Storage.prototype, 'getItem')
      .mockImplementationOnce(() => 'true')
      .mockImplementationOnce(() => 'DUMMY')
      .mockImplementationOnce(() => '123')
      .mockImplementationOnce(() => 'true');
    expect(getPreloadedState()).toEqual({
      navigation: { ...initialState, width: 123, filter: 'DUMMY', favorites: true },
      theme: true,
    });
  });
});

describe('getPersistanceMiddlewares', () => {
  const setItemSpy = vi.spyOn(Storage.prototype, 'setItem');
  const mockStore = {
    dispatch: vi.fn(),
    getState: vi.fn().mockImplementation(() => ({
      navigation: {
        favorites: true,
        filter: 'DUMMY',
        width: 123,
      },
      theme: true,
    })),
  };
  getPersistanceMiddlewares();
  it('should create 2 middlewares', () => {
    expect(createDebouncedMiddleware).toHaveBeenCalledTimes(4);
  });
  it('should save navigation filter', () => {
    const calls = (createDebouncedMiddleware as MockedFunction<typeof createDebouncedMiddleware>)
      .mock.calls;
    expect(calls[0].length).toBe(2);
    expect(calls[0][0].length).toBe(1);
    expect(calls[0][0][0]('DUMMY')).toEqual(SET_NAVIGATION_FILTER_TEXT('DUMMY'));
    calls[0][1](mockStore);
    expect(setItemSpy).toHaveBeenCalledWith('navigation-filter', 'DUMMY');
  });
  it('should save navigation width', () => {
    const calls = (createDebouncedMiddleware as MockedFunction<typeof createDebouncedMiddleware>)
      .mock.calls;
    expect(calls[1].length).toBe(2);
    expect(calls[1][0].length).toBe(2);
    expect(calls[1][0][0](123)).toEqual(SET_NAVIGATION_WIDTH(123));
    expect(calls[1][0][1]()).toEqual(TOGGLE_NAVIGATION());
    calls[1][1](mockStore);
    expect(setItemSpy).toHaveBeenCalledWith('navigation-width', '123');
  });
  it('should save favorites', () => {
    const calls = (createDebouncedMiddleware as MockedFunction<typeof createDebouncedMiddleware>)
      .mock.calls;
    expect(calls[2].length).toBe(2);
    expect(calls[2][0].length).toBe(1);
    expect(calls[2][0][0]()).toEqual(TOGGLE_FAVORITES());
    calls[2][1](mockStore);
    expect(setItemSpy).toHaveBeenCalledWith('navigation-favorites', 'true');
  });
  it('should save theme', () => {
    const calls = (createDebouncedMiddleware as MockedFunction<typeof createDebouncedMiddleware>)
      .mock.calls;
    expect(calls[3].length).toBe(2);
    expect(calls[3][0].length).toBe(1);
    expect(calls[3][0][0](true)).toEqual(SET_DARK_THEME(true));
    calls[3][1](mockStore);
    expect(setItemSpy).toHaveBeenCalledWith('dark-mode', 'true');
  });
});
