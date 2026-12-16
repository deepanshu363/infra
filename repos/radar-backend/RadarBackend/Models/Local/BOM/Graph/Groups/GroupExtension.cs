namespace RadarBackend.Models.Local.BOM.Graph.Groups
{
    /// <summary>
    /// Extension for the GraphGroup enum
    /// </summary>
    public static class GroupExtension
    {
        /// <summary>
        /// Gets the name of the group from the Name attribute
        /// </summary>
        /// <param name="value">The enum to get the name for</param>
        /// <returns>The name of the graph group</returns>
        public static string GetName(this GraphGroup value)
        {
            var type = value.GetType();
            var fieldInfo = type.GetField(value.ToString());
            var nameAttribute = fieldInfo.GetCustomAttributes(typeof(NameAttribute), false) as NameAttribute[];
            return nameAttribute.Length > 0 ? nameAttribute[0].Value : null;
        }

        /// <summary>
        /// Gets the color of the group from the Color attribute
        /// </summary>
        /// <param name="value">The enum to get the color for</param>
        /// <returns>The color of the graph group</returns>
        public static string GetColor(this GraphGroup value)
        {
            var type = value.GetType();
            var fieldInfo = type.GetField(value.ToString());
            var colorAttribute = fieldInfo.GetCustomAttributes(typeof(ColorAttribute), false) as ColorAttribute[];
            return colorAttribute.Length > 0 ? colorAttribute[0].Value : null;
        }
    }
}
