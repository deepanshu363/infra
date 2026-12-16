import { WithChildrenProps } from '../../../Utility/WithChildrenProps';

export const H4 = ({ children }: WithChildrenProps) => (
  <h4
    className="border-bottom border-gray"
    style={{
      padding: 5,
      marginTop: 15,
      marginLeft: -5,
      marginRight: -5,
    }}
  >
    {children}
  </h4>
);
