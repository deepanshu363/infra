namespace RadarBackend.Models.Local.BOM.Graph.Groups
{
    /// <summary>
    /// Color attribute for the GraphGroup enum
    /// </summary>
    public class ColorAttribute : Attribute
    {
        /// <summary>
        /// The CSS value of the color
        /// </summary>
        public string Value { get; }

        /// <summary>
        /// Default constructor
        /// </summary>
        /// <param name="value">The CSS value of the color</param>
        public ColorAttribute(string value)
        {
            Value = value;
        }
    }
}
