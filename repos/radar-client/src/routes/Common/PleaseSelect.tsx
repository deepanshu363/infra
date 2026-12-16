import { WithStyleProps } from '../Utility/WithStyleProps';

/**
 * Saves some copy/pasting...
 *
 * @param props The component props
 * @param props.style Any additional styles
 */
export const PleaseSelect = ({ style }: WithStyleProps) => (
  <div style={style}>Please select an option above&hellip;</div>
);
