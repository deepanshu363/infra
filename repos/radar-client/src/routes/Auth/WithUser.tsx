import Loading from '../Common/Loading';
import { Banner } from '../Common/Layout/Banner';
import { FETCH_BANNER } from '../../redux/slices/common';
import { FETCH_USERNAME, FETCH_USER_PERMISSIONS } from '../../redux/slices/user';
import { Page } from '../Common/Layout/Page';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithChildrenProps } from '../Utility/WithChildrenProps';
import { WithDelay } from '../Utility/WithDelay';
import { WIDTH } from '../../styles/sizes';

/**
 * Blocks the display of its children until the user permissions have been loaded
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithUser = ({ children }: WithChildrenProps) => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_BANNER());
    dispatch(FETCH_USERNAME());
    dispatch(FETCH_USER_PERMISSIONS());
  }, [dispatch]);
  const busy = useAppSelector(state => state.user.fetchingUserPermissions);
  if (busy) {
    return (
      <Page minWidth={WIDTH.narrow}>
        <Loading item="user data" style={{ margin: 15 }} />
      </Page>
    );
  } else {
    return (
      <WithDelay>
        <Banner />
        {children}
      </WithDelay>
    );
  }
};
