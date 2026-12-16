import { describe, expect, it } from 'vitest';
import reducer, {
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
  initialState,
  SET_NOTIFICATION_EMAILS,
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
} from '.';
import { SHOW_EDIT_NOTIFICATION_MODAL } from '../modals';
import { mock_notifications } from '../../../test/mocks/notifications';

describe('notifications slice', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_NOTIFICATIONS', () => {
    expect(
      reducer(
        {
          ...initialState,
          productId: 123,
          notifications: { data: mock_notifications, error: 'OOPS', fetching: false },
        },
        FETCH_NOTIFICATIONS(123),
      ),
    ).toEqual({
      ...initialState,
      productId: 123,
      notifications: { data: mock_notifications, error: '', fetching: true },
    });
  });

  it('should handle FETCH_NOTIFICATIONS with product change', () => {
    expect(
      reducer(
        {
          ...initialState,
          productId: 234,
          notifications: { data: mock_notifications, error: 'OOPS', fetching: false },
        },
        FETCH_NOTIFICATIONS(123),
      ),
    ).toEqual({
      ...initialState,
      productId: 123,
      notifications: { data: [], error: '', fetching: true },
    });
  });

  it('should handle FETCH_NOTIFICATIONS_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, notifications: { data: [], error: '', fetching: true } },
        FETCH_NOTIFICATIONS_FULFILLED(mock_notifications),
      ),
    ).toEqual({
      ...initialState,
      notifications: { data: mock_notifications, error: '', fetching: false },
    });
  });

  it('should handle FETCH_NOTIFICATIONS_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, notifications: { data: [], error: '', fetching: true } },
        FETCH_NOTIFICATIONS_REJECTED('OOPS'),
      ),
    ).toEqual({
      ...initialState,
      notifications: { data: [], error: 'OOPS', fetching: false },
    });
  });

  it('should handle UPDATE_NOTIFICATION', () => {
    expect(reducer(initialState, UPDATE_NOTIFICATION())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_NOTIFICATION_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          notification: {
            ...mock_notifications[0],
            Email: ', , , , DUMMY  , , , , ',
          },
          notifications: {
            data: mock_notifications,
            error: '',
            fetching: false,
          },
        },
        UPDATE_NOTIFICATION_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      managing: false,
      notifications: {
        data: [
          {
            ...mock_notifications[0],
            Email: 'DUMMY',
          },
          mock_notifications[1],
          mock_notifications[2],
        ],
        error: '',
        fetching: false,
      },
    });
  });

  it('should handle UPDATE_NOTIFICATION_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, UPDATE_NOTIFICATION_REJECTED('OOPS')),
    ).toEqual(initialState);
  });

  it('should handle SET_NOTIFICATION_EMAILS', () => {
    expect(reducer(initialState, SET_NOTIFICATION_EMAILS('DUMMY'))).toEqual({
      ...initialState,
      notification: { ...initialState.notification, Email: 'DUMMY' },
    });
  });

  it('should handle SHOW_EDIT_NOTIFICATION_MODAL', () => {
    expect(reducer(initialState, SHOW_EDIT_NOTIFICATION_MODAL(mock_notifications[0]))).toEqual({
      ...initialState,
      notification: mock_notifications[0],
    });
  });
});
