import { describe, expect, it } from 'vitest';
import {
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
  initialState,
  SET_NO_PRODUCT,
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
} from '.';
import reducer from '.';

describe('Redux user reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle SET_NO_PRODUCT', () => {
    expect(
      reducer(
        {
          id: 123,
          name: 'something',
          fetching: false,
          error: 'oops',
          managing: false,
          disabling: false,
        },
        SET_NO_PRODUCT(),
      ),
    ).toEqual(initialState);
  });

  it('should handle FETCH_PRODUCT_ID', () => {
    expect(
      reducer(
        {
          id: 123,
          name: 'something',
          fetching: false,
          error: 'oops',
          managing: false,
          disabling: false,
        },
        FETCH_PRODUCT_ID('DUMMY'),
      ),
    ).toEqual({ ...initialState, fetching: true, name: 'DUMMY' });
  });

  it('should handle FETCH_PRODUCT_ID_FULFILLED', () => {
    expect(reducer({ ...initialState, fetching: true }, FETCH_PRODUCT_ID_FULFILLED(123))).toEqual({
      ...initialState,
      id: 123,
    });
  });

  it('should handle FETCH_PRODUCT_ID_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetching: true }, FETCH_PRODUCT_ID_REJECTED('ERROR')),
    ).toEqual({ ...initialState, error: 'ERROR' });
  });

  it('should handle TOGGLE_FAVORITE', () => {
    expect(
      reducer(
        initialState,
        TOGGLE_FAVORITE({ ProductName: 'test product name', IsFavorite: true }),
      ),
    ).toEqual({ ...initialState, managing: true });
  });

  it('should handle TOGGLE_FAVORITE_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        TOGGLE_FAVORITE_FULFILLED({ ProductName: 'test product name', IsFavorite: true }),
      ),
    ).toEqual(initialState);
  });

  it('should handle TOGGLE_FAVORITE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, TOGGLE_FAVORITE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });
});
