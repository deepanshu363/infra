using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class JenkinsScript
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Name { get; set; } = null!;

    public string Script { get; set; } = null!;

    [InverseProperty("Script")]
    public virtual ICollection<JenkinsScriptRecord> JenkinsScriptRecords { get; set; } = new List<JenkinsScriptRecord>();
}
