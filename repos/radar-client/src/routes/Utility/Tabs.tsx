import { WithChildrenProps } from './WithChildrenProps';

/**
 * A wrapper for `Tab` components, used to display a menu
 *
 * @param props The component props
 * @param props.children A list of `Tab` or `HashTab` components
 */
export const Tabs = ({ children }: WithChildrenProps) => (
  <div
    style={{
      display: 'flex',
      flexShrink: 0,
      flexWrap: 'wrap',
      overflowX: 'hidden',
      width: '100%',
    }}
  >
    {children}
  </div>
);
