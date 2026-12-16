import { useEffect } from 'react';
import { useDispatch } from 'react-redux';
import { useBuildRouteParams } from '../../hooks/useRouteParams';
import {
  SET_ACTIVE_NAVIGATION_PATH,
  SET_NAVIGATION_PATH_STATE,
} from '../../redux/slices/navigation';
import { makeComponentPath, makePath, makeProductPath } from '../../utilities/navigation';

/**
 * This component is used in the router to set an active
 * navigation path in redux and open all the parent nodes
 * leading to it on initial page load.
 *
 * @returns null
 */
export const SetActivePath = () => {
  const dispatch = useDispatch();
  const params = useBuildRouteParams();
  const path = makePath(params);
  const productPath = makeProductPath(params);
  const componentPath = makeComponentPath(params);
  useEffect(() => {
    dispatch(SET_ACTIVE_NAVIGATION_PATH(path));
    if (productPath) {
      dispatch(SET_NAVIGATION_PATH_STATE({ path: productPath, state: true }));
    }
    if (componentPath) {
      dispatch(SET_NAVIGATION_PATH_STATE({ path: componentPath, state: true }));
    }
  }, [dispatch, path, productPath, componentPath]);
  return null;
};
