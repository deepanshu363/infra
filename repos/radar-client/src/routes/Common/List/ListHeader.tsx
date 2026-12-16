import { WithChildrenAndStyleProps } from '../../Utility/WithChildrenProps';

/**
 * The Header to display within `List`
 *
 * @param props The component props
 * @param props.children The value to display in the header
 * @param props.style Optional style over-rides
 */
export const ListHeader = ({ children, style }: WithChildrenAndStyleProps) => (
  <div className="text-primary" style={{ padding: 20, ...style }}>
    {children}
  </div>
);
