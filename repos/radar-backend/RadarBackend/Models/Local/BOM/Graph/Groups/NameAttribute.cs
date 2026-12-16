namespace RadarBackend.Models.Local.BOM.Graph.Groups
{
    /// <summary>
    /// Name attribute for the GraphGroup enum
    /// </summary>
    public class NameAttribute : Attribute
    {
        /// <summary>
        /// The name of the group
        /// </summary>
        public string Value { get; }

        /// <summary>
        /// Default constructor
        /// </summary>
        /// <param name="value">The name of the group</param>
        public NameAttribute(string value)
        {
            Value = value;
        }
    }
}
