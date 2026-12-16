export const help = {
  type: (
    <div>
      <p>
        <strong>Type</strong>
      </p>
      <p>Please select the type of credential to create or edit.</p>
    </div>
  ),
  id: (
    <div>
      <p>
        <strong>Id</strong>
      </p>
      <p>
        The <code>Id</code> must be a string that contains only lowercase alphanumeric characters
        and underscores.
      </p>
      <p>For pre-configured or existsing credentials this value cannot be edited.</p>
    </div>
  ),
  description: (
    <div>
      <p>
        <strong>Description</strong>
      </p>
      <p>
        This field can be used to describe your credential. A default description will be added if
        the field is empty.
      </p>
    </div>
  ),
  username: (
    <div>
      <p>
        <strong>Username</strong>
      </p>
      <p>The name of the user for the credential.</p>
    </div>
  ),
  secret: (
    <div>
      <p>
        <strong>Secret</strong>
      </p>
      <p>
        The secret value is not stored in Radar and must be provided when the credential is created
        and at every update.
      </p>
    </div>
  ),
};
