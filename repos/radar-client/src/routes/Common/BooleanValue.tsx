type BooleanValueProps = {
  children: boolean;
};

/**
 * Renders a 'Yes' or 'No' coloured text based on a boolean value
 *
 * @param props The component props
 * @param props.children The boolean value to display
 */
export const BooleanValue = ({ children }: BooleanValueProps) => (
  <span className={children ? 'text-success' : 'text-danger'}>{children ? 'Yes' : 'No'}</span>
);
