export const help = {
  main: (
    <div>
      <p>
        <strong>Create or Edit a Component</strong>
      </p>
      <p>
        To create a new Component select <code>New Component</code> option from the component
        dropdown and fill in the rest of the fields. View the inline help for details on each field.
      </p>
      <p>
        To edit a Component select the name of the component to be updated from the dropdown and
        fill in the rest of the fields.
      </p>
      <p>
        Upon successful creation/update, the new or updated component will be added to the Products
        tree on the left hand side of this page. If an error occurs, an error message will be
        displayed.
      </p>
    </div>
  ),
  products: (
    <div>
      <p>
        <strong>Product</strong>
      </p>
      <p>The Product you wish to add the new Component to.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  components: (
    <div>
      <p>
        <strong>Component</strong>
      </p>
      <p>
        To create a new component select the <code>New Component</code> option.
      </p>
      <p>To edit an existing component select the name to be updated from the dropdown.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  shortName: (
    <div>
      <p>
        <strong>Short Name</strong>
      </p>
      <p>
        The short name for the Component. This name is used in the Orbit Jenkins path, the Radar URL
        & can be used to mock the Orbit build in the eCM database.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  longName: (
    <div>
      <p>
        <strong>Long Name</strong>
      </p>
      <p>This is the official name for the Component. This name is displayed in Radar.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  whitelistAt: (
    <div>
      <p>
        <strong>Whitelist at</strong>
      </p>
      <p>The milestone at which whitelisting should be triggered.</p>
      <p>
        Some milestones share a promotion state. Due to this, after submitting the form, a different
        milestone may be displayed.
      </p>
    </div>
  ),
  active: (
    <div>
      <p>
        <strong>Active</strong>
      </p>
      <p>
        Click <code>Yes</code> to make the Component active.
      </p>
      <p>
        Click <code>No</code> to make the Component inactive.
      </p>
    </div>
  ),
};
