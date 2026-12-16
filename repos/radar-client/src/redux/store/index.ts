import reducer from '../slices';
import { ajax } from 'rxjs/ajax';
import { createEpicMiddleware } from 'redux-observable';
import { getPersistanceMiddlewares, getPreloadedState } from './persistance';
import { requestFactory } from '../helpers/requestFactory';
import { rootEpic } from '../epics';
import { Tuple, configureStore } from '@reduxjs/toolkit';
import { theme } from './theme';

export const getStore = () => {
  const epicMiddleware = createEpicMiddleware({ dependencies: { ajax, requestFactory } });
  const store = configureStore({
    reducer,
    devTools: true,
    preloadedState: getPreloadedState(),
    middleware: () => new Tuple(...getPersistanceMiddlewares(), epicMiddleware, theme),
  });
  epicMiddleware.run(rootEpic as any);
  return store;
};

export const store = getStore();

export type RootState = ReturnType<typeof store.getState>;

export type AppDispatch = typeof store.dispatch;
