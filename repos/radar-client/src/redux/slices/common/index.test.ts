import { describe, expect, it } from 'vitest';
import reducer, {
  initialState,
  FETCH_BANNER,
  FETCH_BANNER_FULFILLED,
  FETCH_BANNER_REJECTED,
  DISMISS_BANNER,
  HOVER_ON,
  HOVER_OFF,
} from '.';

describe('common slice', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_BANNER', () => {
    expect(reducer(initialState, FETCH_BANNER())).toEqual(initialState);
  });

  it('should handle FETCH_BANNER_FULFILLED with message', () => {
    expect(
      reducer(
        initialState,
        FETCH_BANNER_FULFILLED({ RADAR_BANNER: 'DUMMY', RADAR_BANNER_TYPE: 'danger' }),
      ),
    ).toEqual({
      ...initialState,
      banner: { message: 'DUMMY', open: true, variant: 'danger' },
    });
  });

  it('should handle FETCH_BANNER_FULFILLED with invalid type', () => {
    expect(
      reducer(
        {
          ...initialState,
          banner: {
            message: 'DUMMY',
            open: true,
            variant: 'danger',
          },
        },
        FETCH_BANNER_FULFILLED({ RADAR_BANNER: 'DUMMY', RADAR_BANNER_TYPE: 'invalid' }),
      ),
    ).toEqual({
      ...initialState,
      banner: { message: 'DUMMY', open: true, variant: 'info' },
    });
  });

  it('should handle FETCH_BANNER_FULFILLED without message', () => {
    expect(
      reducer(
        initialState,
        FETCH_BANNER_FULFILLED({ RADAR_BANNER: ' FALSE ', RADAR_BANNER_TYPE: 'info' }),
      ),
    ).toEqual({
      ...initialState,
      banner: { message: '', open: false, variant: 'info' },
    });
  });

  it('should handle FETCH_BANNER_FULFILLED with empty message', () => {
    expect(
      reducer(
        initialState,
        FETCH_BANNER_FULFILLED({ RADAR_BANNER: '', RADAR_BANNER_TYPE: 'info' }),
      ),
    ).toEqual(initialState);
  });

  it('should handle FETCH_BANNER_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          banner: {
            message: 'DUMMY',
            open: true,
            variant: 'info',
          },
        },
        FETCH_BANNER_REJECTED('OOPS'),
      ),
    ).toEqual(initialState);
  });

  it('should handle DISMISS_BANNER', () => {
    expect(
      reducer(
        {
          ...initialState,
          banner: {
            message: 'DUMMY',
            open: true,
            variant: 'info',
          },
        },
        DISMISS_BANNER(),
      ),
    ).toEqual({
      ...initialState,
      banner: { message: 'DUMMY', open: false, variant: 'info' },
    });
  });

  it('should handle HOVER_ON', () => {
    expect(reducer(initialState, HOVER_ON('next'))).toEqual({
      ...initialState,
      hovered: {
        ...initialState.hovered,
        next: true,
      },
    });
  });

  it('should handle HOVER_OFF', () => {
    expect(
      reducer(
        {
          ...initialState,
          hovered: {
            ...initialState.hovered,
            next: true,
          },
        },
        HOVER_OFF('next'),
      ),
    ).toEqual(initialState);
  });
});
