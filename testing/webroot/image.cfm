<!--- the image extension is in the images of Lucee: cfimage works on a file --->
<cfscript>
tmp = getTempDirectory() & "apm-image-" & createUUID();
directoryCreate(tmp);
try {
    img = imageNew("", 10, 10, "rgb", "red");
    imageWrite(img, tmp & "/x.png");
    cfimage(action="convert", source=tmp & "/x.png", destination=tmp & "/y.jpg", overwrite=true);
} finally {
    directoryDelete(tmp, true);
}
writeOutput("image done");
</cfscript>
