import { FETCH_MILESTONES, FETCH_PRODUCTS } from '../../redux/slices/launchpad';
import { Footer } from './Footer';
import { Menu } from './Menu';
import { Page } from '../Common/Layout/Page';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WIDTH } from '../../styles/sizes';
import { WithChildrenProps } from '../Utility/WithChildrenProps';
import { WithLoading } from '../Utility/WithLoading';

export const Launchpad = ({ children }: WithChildrenProps) => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_PRODUCTS());
    dispatch(FETCH_MILESTONES(20));
  }, [dispatch]);
  return (
    <Page minWidth={WIDTH.regular}>
      <Menu />
      <WithLoading
        what="products"
        selector={state => state.launchpad.fetchingProducts}
        error={state => state.launchpad.error}
      >
        <div style={{ margin: 15 }}>{children}</div>
      </WithLoading>
      <Footer />
    </Page>
  );
};
