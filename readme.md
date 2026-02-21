新增映射/api/document
删除映射/api/pdftopng
所有文件都走/api/document用if else判断类型
而不是走/api/document/pdf这样
接收文件
包括

一、pdf
接收文件
缓存到本地  cache/pdf/*.pdf
pdf命名没要求，只要名称不重复即可
然后调用pdf to png to base 64
返回base64
如果  application.yml中配置了cache: enabled: true
则不删除缓存，
若false删除缓存*.pdf


二、html
接收文件 
缓存到本地  cache/html/html/*.html
复制到cache/html 并改名index.html   cache/html/index.html

已知存在接口可以将html转为pdf，
转换后的pdf命名没要求，只要名称不重复即可
curl \
--request POST http://47.98.144.171:59178/forms/chromium/convert/html \
--form files=@/path/to/index.html \
-o my.pdf
将html转为pdf
转换后的pdf放在cache/html/pdf/*.pdf
然后调用pdf to png to base 64
返回base64
如果  application.yml中配置了cache: enabled: true
则不删除缓存，
若false删除缓存*.html和 *.pdf和index.html

三、md
接收文件
缓存到本地  cache/Markdown/md/*.md
复制到cache/Markdown 并改名file.md   cache/Markdown/md/file.md
已知存在接口可以将md转为pdf，
转换后的pdf命名没要求，只要名称不重复即可
curl \
--request POST http://47.98.144.171:59178/forms/chromium/convert/markdown \
--form files=@/src/main/resources/index.html \
--form files=@/cache/Markdown/md/file.md \
-o my.pdf
这里的index.html在src/main/resources/index.html
将md转为pdf
转换后的pdf放在cache/Markdown/pdf/*.pdf
然后调用pdf to png to base 64
返回base64
如果  application.yml中配置了cache: enabled: true
则不删除缓存，
若false删除缓存*.md和 *.pdf和file.md,注意src/main/resources/index.html不需要删除



四、.123 .602 .abw .bib .bmp .cdr .cgm .cmx .csv .cwk .dbf .dif .doc .docm .docx .dot .dotm .dotx .dxf .emf .eps .epub .fodg .fodp .fods .fodt .fopd .gif .htm .html .hwp .jpeg .jpg .key .ltx .lwp .mcw .met .mml .mw .numbers .odd .odg .odm .odp .ods .odt .otg .oth .otp .ots .ott .pages .pbm .pcd .pct .pcx .pdb .pdf .pgm .png .pot .potm .potx .ppm .pps .ppt .pptm .pptx .psd .psw .pub .pwp .pxl .ras .rtf .sda .sdc .sdd .sdp .sdw .sgl .slk .smf .stc .std .sti .stw .svg .svm .swf .sxc .sxd .sxg .sxi .sxm .sxw .tga .tif .tiff .txt .uof .uop .uos .uot .vdx .vor .vsd .vsdm .vsdx .wb2 .wk1 .wks .wmf .wpd .wpg .wps .xbm .xhtml .xls .xlsb .xlsm .xlsx .xlt .xltm .xltx .xlw .xml .xpm .zabw
接收文件
缓存到本地  cache/Document/*.*       命名没要求，只要名称不重复即可
已知存在接口可以将以上文件转为pdf，
转换后的pdf命名没要求，只要名称不重复即可
curl \
--request POST http://47.98.144.171:59178/forms/libreoffice/convert \
--form files=@/path/to/file.docx \
-o my.pdf

将文件转为pdf
转换后的pdf放在cache/Document/pdf/*.pdf
然后调用pdf to png to base 64
返回base64
如果  application.yml中配置了cache: enabled: true
则不删除缓存，
若false删除缓存*.*和 *.pdf


