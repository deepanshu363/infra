import debounce from 'lodash/debounce';
import reducers from '../slices';
import { ActionCreatorWithOptionalPayload } from '@reduxjs/toolkit';
import { AnyAction, Dispatch, Middleware, MiddlewareAPI } from 'redux';

/**
 * Creates a debounced middleware that executes
 * a callback when it matches an action. It will
 * run at most once every second for performance
 * reasons.
 */
export const createDebouncedMiddleware = (
  reference: ActionCreatorWithOptionalPayload<any>[],
  callback: (store: MiddlewareAPI<Dispatch<AnyAction>, ReturnType<typeof reducers>>) => void,
): Middleware => {
  const debounced = debounce(callback, 1000);
  return store => next => action => {
    if (reference.some(r => r.match(action))) {
      debounced(store);
    }
    return next(action);
  };
};
