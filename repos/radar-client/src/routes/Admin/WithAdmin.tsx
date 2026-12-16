import { Menu } from './Menu';
import { Page } from '../Common/Layout/Page';
import { WIDTH } from '../../styles/sizes';
import { WithChildrenProps } from '../Utility/WithChildrenProps';

/**
 * Wrapper for admin pages
 */
export const WithAdmin = ({ children }: WithChildrenProps) => (
  <Page minWidth={WIDTH.regular}>
    <Menu />
    {children}
  </Page>
);
