import { ConfluenceLink } from '../../Common/ConfluenceLink';

/**
 * The footer to display under the triggers table
 */
export const Footer = () => (
  <div style={{ textAlign: 'right', margin: '0 15px' }}>
    <ConfluenceLink icon url="TRIGGERS">
      View build triggers documentation
    </ConfluenceLink>
  </div>
);
