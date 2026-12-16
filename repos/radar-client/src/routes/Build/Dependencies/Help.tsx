import { WithChildrenAndStyleProps } from '../../Utility/WithChildrenProps';

export const Help = ({ children, style }: WithChildrenAndStyleProps) => (
  <div
    className="border border-gray text-body bg-body"
    style={{
      position: 'absolute',
      zIndex: 1000,
      width: 300,
      borderRadius: 5,
      boxShadow: '0 10px 20px rgba(0,0,0,0.25)',
      fontSize: 13,
      top: 45,
      textAlign: 'left',
      paddingTop: 10,
      paddingBottom: 10,
      paddingLeft: 15,
      paddingRight: 15,
      ...style,
    }}
  >
    {children}
  </div>
);
