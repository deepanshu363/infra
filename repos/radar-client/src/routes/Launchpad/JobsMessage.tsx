import { Message } from '../Common/Message';

export const JobsMessage = () => (
  <Message variant="info" style={{ margin: 0 }}>
    <p>The management of jobs has been moved.</p>
    Please select your product from the navigation tree on the left, then click the{' '}
    <code>Jobs</code> menu option.
  </Message>
);
