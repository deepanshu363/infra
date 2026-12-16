import { Menu } from './Menu';
import { Page } from '../Common/Layout/Page';
import { SetActivePath } from '../Navigation/SetActivePath';
import { WithProductId } from './WithProductId';
import { WIDTH } from '../../styles/sizes';
import { WithChildrenProps } from '../Utility/WithChildrenProps';

/**
 * Wrapper for product management pages
 */
export const WithProduct = ({ children }: WithChildrenProps) => (
  <Page minWidth={WIDTH.regular}>
    <SetActivePath />
    <Menu />
    <WithProductId>{children}</WithProductId>
  </Page>
);
